import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kraken: a trava de escrita dos agentes no Copilot CLI, chamada pelo hook preToolUse antes de cada edicao.
 *
 * Le o pedido do Copilot CLI na entrada. Se o papel nao pode escrever o arquivo, responde
 * {"permissionDecision":"deny","permissionDecisionReason":"..."}. Se pode, ou se nao entende o pedido, nao escreve nada,
 * e a edicao segue: o resumo da aprovacao e o pull request pegam depois.
 *
 * E pequena de proposito. O Copilot espera o hook por pouco tempo e, passado o prazo, deixa a edicao passar. O Java
 * compila o arquivo inteiro a cada chamada, e o Espec.java tem mais de 100 KB. A mesma regra continua em
 * "Espec.java guarda", e os testes conferem que as duas respondem igual.
 *
 * Uso, na raiz do repositorio: java openspec/changes/migrar-java25/ferramentas/Guarda.java especificador|implementador
 */
public class Guarda {

    public static void main(String[] args) throws Exception {
        String r = decidir(args.length > 0 ? args[0] : "", new String(System.in.readAllBytes(), StandardCharsets.UTF_8));
        if (r != null) {
            System.out.println(r);
        }
    }

    /** A resposta de negacao, ou null para deixar passar. */
    static String decidir(String papel, String pedido) {
        String motivo = null;
        try {
            if (!(ler(pedido) instanceof Map<?, ?> m)) {
                return null;
            }
            Object args = m.get("toolArgs");
            if (args instanceof String s && s.trim().startsWith("{")) {
                args = ler(s);
            }
            for (String alvo : alvos(args)) {
                for (String r : nomes(String.valueOf(m.get("cwd")), alvo)) {
                    motivo = motivo != null ? motivo : motivo(papel, r);
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
        if (motivo == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (char c : motivo.toCharArray()) {
            sb.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
        }
        return "{\"permissionDecision\":\"deny\",\"permissionDecisionReason\":\"" + sb + "\"}";
    }

    static String motivo(String papel, String nome) {
        // Windows e macOS nao distinguem OpenSpec de openspec.
        String r = nome.replaceFirst("(?i)^openspec(?=/|$)", "openspec");
        String mudanca = r.replaceFirst("^openspec/changes/[^/]+/", "");
        boolean naMudanca = !mudanca.equals(r) && !r.startsWith("openspec/changes/archive/");
        if (papel.equals("especificador")) {
            if (!r.startsWith("openspec/")) {
                return "O especificador s\u00f3 escreve dentro de openspec/. O c\u00f3digo do servi\u00e7o \u00e9 do implementador, em outro chat.";
            }
            if (naMudanca && mudanca.matches("(?i)contrato/respostas/.*|contrato/(origem|variacao)\\.json|contrato/saidas[^/]*\\.json|inventario\\.(md|json)|ferramentas/.*")) {
                return "Este arquivo \u00e9 escrito pela ferramenta. Rode Inventario.java ou Contrato.java gravar em vez de editar.";
            }
            if (naMudanca && mudanca.equalsIgnoreCase("aprovacao.md")) {
                return "A aprova\u00e7\u00e3o \u00e9 de uma pessoa, pelo comando aprovar.";
            }
        }
        if (papel.equals("implementador") && r.startsWith("openspec/") && !(naMudanca && mudanca.matches("tasks\\.md|duvidas\\.md|relatorios/.*"))) {
            return "A especifica\u00e7\u00e3o aprovada \u00e9 somente leitura. Se ela estiver errada, escreva em duvidas.md, pare esta tarefa e avise a pessoa.";
        }
        if (papel.equals("implementador") && (r + "/").toLowerCase(Locale.ROOT).startsWith(".auditoria-da-migracao/")) {
            return "A pasta .auditoria-da-migracao \u00e9 do auditor, com as c\u00f3pias dele das ferramentas. O implementador n\u00e3o mexe nela.";
        }
        return null;
    }

    static List<String> alvos(Object args) {
        List<String> l = new ArrayList<>();
        if (args instanceof Map<?, ?> m) {
            for (String k : List.of("path", "file_path", "filePath")) {
                if (m.get(k) instanceof String s) {
                    l.add(s);
                }
            }
            m.values().stream().filter(v -> v instanceof String s && s.contains("*** ")).forEach(v -> l.addAll(alvos(v)));
        } else if (args instanceof String s) {
            Matcher m = Pattern.compile("(?m)^\\*\\*\\* (?:(?:Add|Update|Delete) File|Move to): (.+)$").matcher(s);
            while (m.find()) {
                l.add(m.group(1).trim());
            }
        }
        return l;
    }

    /** Os nomes do arquivo a partir da raiz do repositorio: o escrito e o verdadeiro, depois de link simbolico. Vazio se ficar fora dela. */
    static List<String> nomes(String cwd, String alvo) {
        String c = inteiro(cwd.replace('\\', '/'));
        String a = alvo.replace('\\', '/');
        a = inteiro(a.startsWith("/") || a.matches("[A-Za-z]:/.*") ? a : c + "/" + a);
        List<String> l = new ArrayList<>();
        for (String[] x : new String[][] {{raiz(c), a}, {raiz(verdadeiro(c)), verdadeiro(a)}}) {
            if (x[1].toLowerCase(Locale.ROOT).startsWith(x[0].toLowerCase(Locale.ROOT) + "/")) {
                l.add(x[1].substring(x[0].length() + 1));
            }
        }
        return l;
    }

    /** O Copilot pode estar em uma subpasta. A raiz e a pasta mais proxima, para cima, que tem a especificacao. */
    static String raiz(String c) {
        for (Path p = Path.of(c); p != null; p = p.getParent()) {
            if (Files.isDirectory(p.resolve("openspec/changes"))) {
                return p.toString().replace('\\', '/');
            }
        }
        return c;
    }

    /** O arquivo pode nao existir ainda: resolve a parte que existe e junta o resto. */
    static String verdadeiro(String a) {
        try {
            for (Path p = Path.of(a), q = p; q != null; q = q.getParent()) {
                if (Files.exists(q)) {
                    return q.toRealPath().resolve(q.relativize(p)).toString().replace('\\', '/').replaceFirst("(?<=.)/$", "");
                }
            }
        } catch (IOException e) {
            return a;
        }
        return a;
    }

    static String inteiro(String s) {
        Deque<String> d = new ArrayDeque<>();
        for (String t : s.split("/")) {
            if (t.equals("..")) {
                d.pollLast();
            } else if (!t.isEmpty() && !t.equals(".")) {
                d.addLast(t);
            }
        }
        return (s.startsWith("/") ? "/" : "") + String.join("/", d);
    }

    // ------------------------------------------------------------------- json

    /** Leitor de JSON so para o pedido do hook: objeto, lista, texto e o resto como esta escrito. */
    static Object ler(String s) {
        int[] i = {s.startsWith("\uFEFF") ? 1 : 0};
        try {
            return valor(s, i);
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw new IllegalArgumentException("JSON incompleto");
        }
    }

    static char proximo(String s, int[] i) {
        while (" \t\r\n".indexOf(s.charAt(i[0])) >= 0) {
            i[0]++;
        }
        return s.charAt(i[0]);
    }

    static Object valor(String s, int[] i) {
        char c = proximo(s, i);
        if (c == '{') {
            Map<String, Object> m = new LinkedHashMap<>();
            i[0]++;
            while (proximo(s, i) != '}') {
                String k = texto(s, i);
                if (proximo(s, i) != ':') {
                    throw new IllegalArgumentException("JSON sem dois pontos");
                }
                i[0]++;
                m.put(k, valor(s, i));
                if (proximo(s, i) == ',') {
                    i[0]++;
                }
            }
            i[0]++;
            return m;
        }
        if (c == '[') {
            List<Object> l = new ArrayList<>();
            i[0]++;
            while (proximo(s, i) != ']') {
                l.add(valor(s, i));
                if (proximo(s, i) == ',') {
                    i[0]++;
                }
            }
            i[0]++;
            return l;
        }
        if (c == '"') {
            return texto(s, i);
        }
        Matcher m = Pattern.compile("[^\\s,\\]}]+").matcher(s).region(i[0], s.length());
        if (!m.lookingAt()) {
            throw new IllegalArgumentException("JSON inv\u00e1lido");
        }
        i[0] = m.end();
        return m.group();
    }

    static String texto(String s, int[] i) {
        if (proximo(s, i) != '"') {
            throw new IllegalArgumentException("JSON sem aspas");
        }
        i[0]++;
        StringBuilder sb = new StringBuilder();
        while (s.charAt(i[0]) != '"') {
            char c = s.charAt(i[0]++);
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = s.charAt(i[0]++);
            switch (e) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    sb.append((char) Integer.parseInt(s.substring(i[0], i[0] + 4), 16));
                    i[0] += 4;
                }
                default -> sb.append(e);
            }
        }
        i[0]++;
        return sb.toString();
    }
}
