import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;

/**
 * Testa o Libs.java sem rede: jars montados aqui e um Maven de mentira no PATH, para Linux e Mac.
 * A consulta com o Maven de verdade, em um repositorio com senha, foi feita a parte, no historico do Git (laboratorio/libs/provar.sh).
 * Uso, na raiz deste repositorio: java testes/TestesLibs.java
 */
public class TestesLibs {

    static final List<String> FALHAS = new ArrayList<>();
    static int certos;
    static Path raiz;
    static Path classes;

    record Saida(int codigo, String texto) { }

    public static void main(String[] args) throws Exception {
        raiz = Files.createTempDirectory("kraken-libs-teste");
        try {
            classes = Files.createDirectories(raiz.resolve("classes"));
            Path copia = Path.of("skills/kraken-libs/scripts/Libs.java");
            certo("a copia da skill compila", ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(), copia.toString()) == 0, "");
            StringBuilder sb = new StringBuilder();
            for (char c : Files.readString(Path.of("fontes/Libs.java")).replace("\r\n", "\n").toCharArray()) {
                sb.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
            }
            certo("a copia e igual a fonte", sb.toString().equals(Files.readString(copia).replace("\r\n", "\n")), "rode java testes/Copiar.java");
            jars();
            versoes();
            respostas();
            projeto();
        } finally {
            try (Stream<Path> s = Files.walk(raiz)) {
                s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        FALHAS.forEach(f -> System.out.println("FALHOU " + f));
        System.out.println(certos + " certos, " + FALHAS.size() + " falhas.");
        System.exit(FALHAS.isEmpty() ? 0 : 1);
    }

    static void certo(String nome, boolean ok, Object detalhe) {
        if (ok) {
            certos++;
        } else {
            FALHAS.add(nome + "\n    " + detalhe);
        }
    }

    // -------------------------------------------------------------------- jars

    /** Compila as fontes e guarda no jar so as classes de lib/. As outras fazem o papel das bibliotecas de fora. */
    static Path jar(String nome, String release, Map<String, String> fontes, Map<String, String> arquivos) throws Exception {
        Path src = Files.createDirectories(raiz.resolve(nome + "-src"));
        Path out = Files.createDirectories(raiz.resolve(nome + "-out"));
        List<String> a = new ArrayList<>(List.of("--release", release, "-proc:none", "-Xlint:-options", "-d", out.toString()));
        for (Map.Entry<String, String> e : fontes.entrySet()) {
            Path f = src.resolve(e.getKey().replace('.', '/') + ".java");
            Files.createDirectories(f.getParent());
            Files.writeString(f, "package " + e.getKey().substring(0, e.getKey().lastIndexOf('.')) + "; " + e.getValue());
            a.add(f.toString());
        }
        ByteArrayOutputStream erro = new ByteArrayOutputStream();
        certo("compila " + nome, ToolProvider.getSystemJavaCompiler().run(null, null, erro, a.toArray(String[]::new)) == 0, erro);
        Path jar = raiz.resolve(nome + ".jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar)); Stream<Path> s = Files.walk(out)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".class")).toList()) {
                String n = out.relativize(p).toString().replace('\\', '/');
                if (n.startsWith("lib/")) {
                    por(z, n, Files.readAllBytes(p));
                }
            }
            for (Map.Entry<String, String> e : arquivos.entrySet()) {
                por(z, e.getKey(), e.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return jar;
    }

    static void por(ZipOutputStream z, String nome, byte[] b) throws IOException {
        z.putNextEntry(new ZipEntry(nome));
        z.write(b);
        z.closeEntry();
    }

    static void jars() throws Exception {
        olha("simples", "SERVE", "compilada para Java 8, que roda no 25", jar("simples", "8", Map.of("lib.A", "public class A { public String x() { return \"javax/ws/rs/Path\"; } }"), Map.of()));
        olha("jaxrs", "NÃO SERVE", "javax.ws.rs", jar("jaxrs", "8", Map.of("javax.ws.rs.Path", "public @interface Path { String value(); }", "lib.A", "@javax.ws.rs.Path(\"/a\") public class A { }"), Map.of()));
        olha("nonnull nao e Java EE", "SERVE", "Java 8", jar("nonnull", "8", Map.of("javax.annotation.Nonnull", "public @interface Nonnull { }", "lib.A", "public class A { @javax.annotation.Nonnull public String x() { return \"\"; } }"), Map.of()));
        olha("PostConstruct e", "NÃO SERVE", "javax.annotation.PostConstruct", jar("post", "8", Map.of("javax.annotation.PostConstruct", "import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) public @interface PostConstruct { }", "lib.A", "public class A { @javax.annotation.PostConstruct void x() { } }"), Map.of()));
        olha("xa continua no Java", "SERVE", "Java 17", jar("xa", "17", Map.of("lib.A", "public class A { public javax.transaction.xa.XAResource r; public javax.sql.DataSource d; }"), Map.of()));
        olha("os dois", "OLHAR", "usa jakarta e ainda cita javax.inject", jar("dois", "17", Map.of("javax.inject.Inject", "public @interface Inject { }", "jakarta.inject.Inject", "public @interface Inject { }", "lib.A", "public class A { @javax.inject.Inject int a; @jakarta.inject.Inject int b; }"), Map.of()));
        olha("websphere", "NÃO SERVE", "com.ibm.websphere", jar("was", "8", Map.of("com.ibm.websphere.Cache", "public class Cache { }", "lib.A", "public class A { com.ibm.websphere.Cache c; }"), Map.of()));
        olha("jackson 2", "OLHAR", "usa o Jackson 2", jar("j2", "17", Map.of("com.fasterxml.jackson.databind.ObjectMapper", "public class ObjectMapper { }", "lib.A", "public class A { com.fasterxml.jackson.databind.ObjectMapper m; }"), Map.of()));
        olha("jax-rs jakarta", "OLHAR", "só com a D01 em CXF", jar("jrs", "17", Map.of("jakarta.ws.rs.Path", "public @interface Path { }", "lib.A", "@jakarta.ws.rs.Path public class A { }"), Map.of()));
        String chave = "org.springframework.boot.autoconfigure.EnableAutoConfiguration=lib.A\n";
        String imports = "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports";
        olha("spring.factories sozinho", "NÃO SERVE", "spring.factories", jar("sf", "17", Map.of("lib.A", "public class A { }"), Map.of("META-INF/spring.factories", chave)));
        olha("com imports", "SERVE", "age sem ninguém chamar: A", jar("imp", "17", Map.of("lib.A", "public class A { }"), Map.of("META-INF/spring.factories", chave, imports, "# nota\nlib.A\n")));
        Path quebrado = raiz.resolve("futuro.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(quebrado))) {
            por(z, "lib/F.class", new byte[] {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 0, 0, 0, 70, 0, 1});
        }
        olha("Java 26", "NÃO SERVE", "mais novo que o 25", quebrado);
        Path cita = jar("cita", "17", Map.of("org.springframework.Velha", "public class Velha { }", "lib.A", "public class A { org.springframework.Velha v; }"), Map.of());
        Saida s = libs(raiz, "olhar", cita.toString(), "--jars", Files.createDirectories(raiz.resolve("vazia")).toString());
        certo("classe do Spring que nao existe ao lado", s.codigo == 1 && s.texto.contains("org.springframework.Velha"), s.texto);
    }

    static void olha(String nome, String veredito, String trecho, Path jar) throws Exception {
        Saida s = libs(raiz, "olhar", jar.toString());
        certo("olhar: " + nome, s.texto.startsWith(veredito + ":") && s.texto.contains(trecho) && s.codigo == (veredito.equals("SERVE") ? 0 : 1), s.texto);
    }

    // ------------------------------------------------------- versoes, respostas

    static Object chamar(String metodo, Class<?>[] tipos, Object... args) throws Exception {
        try (var l = new java.net.URLClassLoader(new java.net.URL[] {classes.toUri().toURL()})) {
            var m = l.loadClass("Libs").getDeclaredMethod(metodo, tipos);
            m.setAccessible(true);
            Object r = m.invoke(null, args);
            return r instanceof Record ? r.toString() : r;
        }
    }

    static void versoes() throws Exception {
        List<String> ordem = List.of("1.0-RC1", "1.0", "1.0-jakarta", "1.0.1", "1.9", "1.10", "2.0.0.RC2", "2.0.0", "10.0");
        for (int i = 0; i + 1 < ordem.size(); i++) {
            for (int k = i + 1; k < ordem.size(); k++) {
                int ida = (int) chamar("comparar", new Class<?>[] {String.class, String.class}, ordem.get(i), ordem.get(k));
                int volta = (int) chamar("comparar", new Class<?>[] {String.class, String.class}, ordem.get(k), ordem.get(i));
                certo(ordem.get(i) + " vem antes de " + ordem.get(k), ida < 0 && volta > 0, ida + " " + volta);
            }
        }
        certo("1.0 e 1.0.0.RELEASE sao iguais", (int) chamar("comparar", new Class<?>[] {String.class, String.class}, "1.0", "1.0.0.RELEASE") == 0, "");
        for (String v : List.of("1.0-SNAPSHOT", "4.0.0-RC1", "4.0.0-M3", "2.0-beta-1", "1.0.0.CR2")) {
            certo(v + " e de teste", (boolean) chamar("deTeste", new Class<?>[] {String.class}, v), "");
        }
        for (String v : List.of("1.0", "3.0.1-jakarta", "2.0.0.RELEASE", "2.0-march")) {
            certo(v + " nao e de teste", !(boolean) chamar("deTeste", new Class<?>[] {String.class}, v), "");
        }
    }

    static void respostas() throws Exception {
        responde("manter", "tipo=manter, alvos=[g:a]");
        responde("Mantém, mas veja com o dono", "tipo=manter, alvos=[g:a]");
        responde("não manter", "tipo=outra, alvos=[]");
        responde("trocar por br.com.x:nova-lib", "tipo=trocar, alvos=[br.com.x:nova-lib]");
        responde("trocar a g:a por g:b, veja https://wiki/pagina às 10:30", "tipo=trocar, alvos=[g:b]");
        responde("trocar pela nova", "tipo=trocar, alvos=[]");
        responde("sem lib: usar o RestClient do Spring", "tipo=sem lib, alvos=[]");
        String aberta = (String) chamar("resposta", new Class<?>[] {String.class, String.class}, "- [ ] DUVIDA-06: Lib da empresa `g:a` 1.0. O que fazer: `manter`?", "g:a");
        certo("linha aberta nao tem resposta", aberta.contains("tipo=aberta"), aberta);
    }

    static void responde(String texto, String espera) throws Exception {
        String r = (String) chamar("resposta", new Class<?>[] {String.class, String.class}, "- [x] DUVIDA-06: Lib da empresa `g:a` 1.0. O que fazer: `manter`? Resposta: " + texto + " (Ana Souza, 25/12/2026)", "g:a");
        certo("resposta: " + texto, r.contains(espera), r);
    }

    // ----------------------------------------------------------------- projeto

    static void projeto() throws Exception {
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            System.out.println("Pulei os testes com o Maven de mentira: ele é um script de Linux e Mac.");
            return;
        }
        Path p = Files.createDirectories(raiz.resolve("projeto"));
        Path mudanca = Files.createDirectories(p.resolve("openspec/changes/migrar-java25"));
        Files.writeString(p.resolve("pom.xml"), "<project><parent><groupId>corp.pai</groupId><artifactId>pai</artifactId><version>7</version></parent><groupId>corp.app</groupId><artifactId>app</artifactId><version>1</version>"
                + "<properties><v>1.2</v></properties><dependencies><dependency><groupId>corp.a</groupId><artifactId>um</artifactId><version>${v}</version></dependency></dependencies></project>");
        Files.writeString(mudanca.resolve("proposal.md"), "# Proposal\n\n## Dúvidas\n\n- [ ] DUVIDA-05: Alguém lê?\n- [ ] DUVIDA-06: PREENCHER, ou apague a linha\n");
        Files.writeString(mudanca.resolve("inventario.json"), "{\"onde\": [\"um-1.2.jar (FiltroUm)\"]}");
        Files.createDirectories(p.resolve("target/libs"));
        Files.copy(jar("um-1.2", "8", Map.of("lib.um.A", "public class A { }"), Map.of()), p.resolve("target/libs/um-1.2.jar"));
        Files.copy(jar("dois-2", "8", Map.of("lib.dois.B", "public class B { }"), Map.of()), p.resolve("target/libs/dois-2.jar"));
        Files.copy(jar("tres-3", "8", Map.of("lib.tres.C", "public class C { }"), Map.of()), p.resolve("target/libs/tres-3.jar"));
        Path codigo = Files.createDirectories(p.resolve("src/main/java/app"));
        Files.writeString(codigo.resolve("X.java"), "package app;\n\nimport lib.um.A;\nimport lib.tres.C;\nclass X { }\n");
        Path bin = Files.createDirectories(raiz.resolve("bin"));
        Path mvn = bin.resolve("mvn");
        String arvore = "corp.app:app:war:1\n+- corp.a:um:jar:1.2:compile\n|  +- corp.a:dois:jar:2:compile\n|  \\- corp.b:tres:jar:3:runtime\n\\- org.fora:lib:jar:sources:9:provided\n";
        // O de verdade escreve, ao lado da lista de versoes, o que cada repositorio respondeu. Aqui ele nao mostra "Downloaded from", como acontece com -ntp.
        Path local = Files.createDirectories(raiz.resolve("m2/corp/a/um"));
        Files.createDirectories(raiz.resolve("m2/corp/a/nada"));
        Files.writeString(local.resolve("maven-metadata-corp.xml"), "<metadata><versioning><versions><version>1.2</version><version>2.0</version></versions></versioning></metadata>");
        Files.writeString(mvn, "#!/bin/sh\nM='" + raiz.resolve("m2") + "'; echo \"[DEBUG] Using local repository at $M\"; H=$(date +%s)999\nfor a in \"$@\"; do case \"$a\" in"
                + " -DoutputFile=*) cat '" + raiz.resolve("arvore.txt") + "' > \"${a#-DoutputFile=}\";;"
                + " -Dartifact=corp.a:um:LATEST:pom) printf 'maven-metadata-corp.xml.lastUpdated=%s\\nmaven-metadata-central.xml.lastUpdated=%s\\nmaven-metadata-central.xml.error=\\n' $H $H > $M/corp/a/um/resolver-status.properties;;"
                + " -Dartifact=corp.a:nada:LATEST:pom) printf 'maven-metadata-velho.xml.lastUpdated=1000\\nmaven-metadata-central.xml.lastUpdated=%s\\nmaven-metadata-central.xml.error=\\n' $H > $M/corp/a/nada/resolver-status.properties; echo 'Could not find metadata corp.a:nada/maven-metadata.xml in local';;"
                + " esac; done\n");
        Files.writeString(raiz.resolve("arvore.txt"), arvore);
        mvn.toFile().setExecutable(true);

        Saida s = libs(p, "listar");
        certo("sem groupId, manda perguntar", s.codigo == 2 && s.texto.contains("corp.a (2)") && s.texto.contains("corp.pai (1)") && s.texto.contains("Pergunte à pessoa"), s.texto);
        s = libs(p, "listar", "--empresa", "corp.a,corp.b,corp.pai", "--gravar");
        String t = Files.readString(mudanca.resolve("proposal.md"));
        certo("grava uma duvida por lib", s.codigo == 0 && t.contains("DUVIDA-06: Lib da empresa `corp.pai:pai` 7, parent") && t.contains("DUVIDA-07: Lib da empresa `corp.a:um` 1.2, declarada") && !t.contains("PREENCHER"), s.texto + t);
        certo("diz onde usa e o que age sozinho", t.contains("src/main/java/app/X.java:3") && t.contains("age sozinha, sem o código chamar: FiltroUm"), t);
        certo("carona sem uso nao vira duvida, e com uso vira", !t.contains("`corp.a:dois`") && t.contains("`corp.b:tres` 3, de carona"), t);
        libs(p, "listar", "--empresa", "corp.a,corp.b,corp.pai", "--gravar");
        certo("rodar de novo nao repete", t.equals(Files.readString(mudanca.resolve("proposal.md"))), Files.readString(mudanca.resolve("proposal.md")));
        s = libs(p, "consultar");
        certo("sem resposta nao consulta", s.codigo == 1 && !s.texto.contains("Consultando") && s.texto.contains("FALTA: 3 lib(s) sem resposta"), s.texto);
        s = libs(p, "conferir", "--empresa", "corp.a");
        certo("conferir cobra a resposta", s.codigo == 1 && s.texto.contains("corp.a:um espera a resposta"), s.texto);

        Files.writeString(mudanca.resolve("proposal.md"), t.replaceAll("(?m)^- \\[ ] (.*`corp.a:um`.*)$", "- [x] $1 Resposta: sem lib: usar o Spring (Ana Souza, 25/12/2026)"));
        s = libs(p, "conferir", "--empresa", "corp.a");
        certo("conferir cobra a D06", s.codigo == 1 && s.texto.contains("D06 do design.md não fala de corp.a:um"), s.texto);
        Files.writeString(mudanca.resolve("design.md"), "### D05 X\n\ncorp.a:um\n\n### D06 Bibliotecas\n\n- `corp.a:um` sai.\n\n### D07 Y\n");
        s = libs(p, "conferir", "--empresa", "corp.a");
        certo("conferir passa", s.codigo == 0, s.texto);
        Files.writeString(mudanca.resolve("tasks.md"), "- [ ] 1.1 PREENCHER\n");
        s = libs(p, "pronta", "--empresa", "corp.a");
        certo("pronta cobra o que falta preencher e as outras duvidas", s.codigo == 1 && s.texto.contains("tasks.md tem 1 linha(s) com PREENCHER") && s.texto.contains("DUVIDA-05"), s.texto);
        certo("pronta cobra a linha que manda abrir a skill", s.texto.contains("tasks.md não manda abrir a skill kraken-atualizar-lib"), s.texto);
        Files.copy(Path.of("skills/kraken-atualizar-lib/assets/tasks.md"), mudanca.resolve("tasks.md"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        s = libs(p, "pronta", "--empresa", "corp.a");
        certo("o modelo da lib ja traz essa linha", s.codigo == 1 && !s.texto.contains("não manda abrir a skill"), s.texto);
        s = libs(p, "consultar", "--artefato", "corp.a:um");
        certo("acha as versoes sem a linha Downloaded", s.codigo == 0 && s.texto.contains("Publicadas: 2, a mais nova é a 2.0. Repositório consultado, pelo id do Maven: corp"), s.texto);
        s = libs(p, "consultar", "--artefato", "corp.a:nada");
        certo("sem a lib, diz que repositorios olhou", s.codigo == 1 && s.texto.contains("Consultados, pelo id do Maven: central. Se o repositório da empresa não está nessa lista"), s.texto);
        s = libs(p, "consultar", "--artefato", "corp.a:outra");
        certo("sem resposta de nenhum repositorio, nao diz que a lib nao existe", s.codigo == 1 && !s.texto.contains("Nenhum repositório consultado"), s.texto);
        s = libs(p, "conferir", "--empresa", "corp.a");
        String antes = s.texto;
        Files.move(mudanca, mudanca.resolveSibling("atualizar-java25"));
        Files.createDirectories(mudanca.resolveSibling("archive"));
        s = libs(p, "conferir", "--empresa", "corp.a");
        certo("com uma mudanca so, acha a pasta dela", s.codigo == 0 && antes.equals(s.texto), antes + s.texto);
        s = libs(p, "listar", "--nada");
        certo("opcao errada", s.codigo == 2, s.texto);
    }

    static Saida libs(Path dir, String... args) throws Exception {
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-XX:TieredStopAtLevel=1", "-cp", classes.toString(), "Libs"));
        c.addAll(List.of(args));
        ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true);
        b.environment().keySet().removeAll(List.of("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS"));
        b.environment().put("PATH", raiz.resolve("bin") + java.io.File.pathSeparator + System.getenv("PATH"));
        Process p = b.start();
        try (OutputStream o = p.getOutputStream()) {
            String t = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return new Saida(p.waitFor(), t);
        }
    }
}
