import java.nio.charset.StandardCharsets;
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
                String r = relativo(String.valueOf(m.get("cwd")), alvo);
                motivo = r == null || motivo != null ? motivo : motivo(papel, r);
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

    static String motivo(String papel, String r) {
        String mudanca = r.replaceFirst("^openspec/changes/[^/]+/", "");
        boolean naMudanca = !mudanca.equals(r) && !r.startsWith("openspec/changes/archive/");
        if (papel.equals("especificador")) {
            if (!r.startsWith("openspec/")) {
                return "O especificador s\u00f3 escreve dentro de openspec/. O c\u00f3digo do servi\u00e7o \u00e9 do implementador, em outro chat.";
            }
            if (naMudanca && mudanca.matches("contrato/respostas/.*|contrato/(origem|variacao)\\.json|contrato/saidas[^/]*\\.json|inventario\\.(md|json)|ferramentas/.*")) {
                return "Este arquivo \u00e9 escrito pela ferramenta. Rode Inventario.java ou Contrato.java gravar em vez de editar.";
            }
            if (naMudanca && mudanca.equals("aprovacao.md")) {
                return "A aprova\u00e7\u00e3o \u00e9 de uma pessoa, pelo comando aprovar.";
            }
        }
        if (papel.equals("implementador") && r.startsWith("openspec/") && !(naMudanca && mudanca.matches("tasks\\.md|duvidas\\.md|relatorios/.*"))) {
            return "A especifica\u00e7\u00e3o aprovada \u00e9 somente leitura. Se ela estiver errada, escreva em duvidas.md, pare esta tarefa e avise a pessoa.";
        }
        if (papel.equals("implementador") && (r + "/").startsWith(".auditoria-da-migracao/")) {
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

    /** Caminho em relacao a raiz do repositorio, com barra normal. Null se ficar fora dela. */
    static String relativo(String cwd, String alvo) {
        String c = inteiro(cwd.replace('\\', '/'));
        String a = alvo.replace('\\', '/');
        a = inteiro(a.startsWith("/") || a.matches("[A-Za-z]:/.*") ? a : c + "/" + a);
        return a.toLowerCase(Locale.ROOT).startsWith(c.toLowerCase(Locale.ROOT) + "/") ? a.substring(c.length() + 1) : null;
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
