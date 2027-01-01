package architecture;

import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

public class LayerTest {
    private static final String ROOT = "com/qingluan/ledger/";
    private final Map<String, String> owners = new TreeMap<>();
    private final Map<String, Set<String>> uses = new TreeMap<>();

    private void read(Path path) throws IOException {
        ClassReader reader = new ClassReader(Files.readAllBytes(path));
        String name = reader.getClassName();
        Set<String> targets = uses.computeIfAbsent(name, unused -> new TreeSet<>());
        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, new ClassWriter(0)) {
            @Override public void visitSource(String source, String debug) {
                if (source != null) owners.put(name, source);
            }
        };
        reader.accept(new ClassRemapper(visitor, new Remapper(Opcodes.ASM9) {
            @Override public String map(String type) {
                if (type.startsWith(ROOT)) targets.add(type);
                return type;
            }
        }), ClassReader.SKIP_FRAMES);
    }

    // Kotlin inline lambdas may carry the source name of a library (e.g. LazyDsl.kt).
    private String sourceOf(String name) {
        int nested = name.indexOf('$');
        if (nested > 0) {
            String outer = owners.get(name.substring(0, nested));
            if (outer != null) return outer;
        }
        return owners.get(name);
    }

    private Map<String,Set<String>> dependencies(Path classes) throws IOException {
        if (Files.isRegularFile(classes)) {
            try (FileSystem fs = FileSystems.newFileSystem(classes)) {
                return dependencies(fs.getPath("/"));
            }
        }
        try(Stream<Path> files = Files.walk(classes.resolve(ROOT))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) read(file);
        }
        Map<String, Set<String>> graph = new TreeMap<>();
        uses.forEach((name, types) -> {
            String file = sourceOf(name);
            if (file == null) return;
            Set<String> out = graph.computeIfAbsent(file, unused -> new TreeSet<>());
            for (String type : types) {
                String target = sourceOf(type);
                if (target != null && !target.equals(file)) out.add(target);
            }
        });
        return graph;
    }

    private static final Path SOURCES = Path.of("src/main/java").resolve(ROOT);

    private static int tier(Path file) {
        return switch (file.getName(0).toString()) {
            case "11-entry" -> 11;
            case "12-coordination" -> switch (file.getName(1).toString()) {
                case "commander" -> 12;
                case "diplomat" -> 13;
                case "data" -> 14;
                default -> throw new AssertionError(file);
            };
            case "13-molecules" -> 15;
            case "14-atoms" -> 16;
            default -> throw new AssertionError(file);
        };
    }

    private static boolean allowed(Path from, Path to) {
        int level = tier(from);
        if (level != tier(to)) return level < tier(to);
        if (level == 16) return false;
        if (level == 15) return from.getName(1).equals(to.getName(1));
        return true;
    }

    // The compiler inlines const val references. Recover object-qualified uses from Kotlin source.
    private static void includeConstants(Map<String,Path> sources, Map<String,Set<String>> graph)
            throws IOException {
        Map<String,String> declarations = new TreeMap<>();
        Map<String,String> code = new TreeMap<>();
        var objectName = java.util.regex.Pattern.compile("\\bobject\\s+(\\w+)\\s*\\{");
        var constant = java.util.regex.Pattern.compile("\\bconst\\s+val\\s+(\\w+)");
        for (var item : sources.entrySet()) {
            String text = Files.readString(SOURCES.resolve(item.getValue()))
                .replaceAll("(?s)/\\*.*?\\*/|(?m)//.*?$", "");
            code.put(item.getKey(), text);
            var objects = objectName.matcher(text);
            while (objects.find()) {
                var names = constant.matcher(text.substring(objects.end()));
                while (names.find()) declarations.put(objects.group(1) + "." + names.group(1), item.getKey());
            }
        }
        code.forEach((file, text) -> declarations.forEach((symbol, owner) -> {
            if (!file.equals(owner) && text.contains(symbol)) {
                graph.computeIfAbsent(file, ignored -> new TreeSet<>()).add(owner);
            }
        }));
    }

    private static void checkCycles(String file, Map<String,Set<String>> graph, Set<String> known,
                                    Set<String> done, Deque<String> stack) {
        if (done.contains(file)) return;
        if (stack.contains(file)) throw new AssertionError("循环依赖 " + stack + " -> " + file);
        stack.addLast(file);
        for (String target : graph.getOrDefault(file, Set.of())) {
            if (known.contains(target)) checkCycles(target, graph, known, done, stack);
        }
        stack.removeLast();
        done.add(file);
    }

    @Test public void productionDependenciesFlowDown() throws Exception {
        Path classes = Path.of(Class.forName("com.qingluan.ledger.MainActivity", false,
            getClass().getClassLoader()).getProtectionDomain().getCodeSource().getLocation().toURI());
        Map<String, Set<String>> graph = dependencies(classes);
        Map<String,Path> sources = new TreeMap<>();
        List<String> errors = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".kt")).toList()) {
                String name = file.getFileName().toString();
                Path relative = SOURCES.relativize(file);
                tier(relative);
                if (sources.put(name, relative) != null) errors.add("重名源码 " + name);
                if (!graph.containsKey(name)) errors.add("缺少编译产物 " + name);
            }
        }
        if (sources.isEmpty()) throw new AssertionError("找不到 Kotlin 源码");
        includeConstants(sources, graph);
        Set<String> visited = new HashSet<>();
        for (String from : sources.keySet()) {
            checkCycles(from, graph, sources.keySet(), visited, new ArrayDeque<>());
            for (String to : graph.getOrDefault(from, Set.of())) {
                if (!sources.containsKey(to)) continue;
                if (tier(sources.get(from)) == 12 && Set.of("Repository.kt", "LedgerDao.kt",
                    "LedgerDatabase.kt").contains(to)) errors.add("页面直接访问数据库 " + from);
                if (!allowed(sources.get(from), sources.get(to))) {
                    errors.add(sources.get(from) + " -> " + sources.get(to));
                }
            }
        }
        if (!errors.isEmpty()) throw new AssertionError(String.join("\n", errors));
    }

    @Test public void forbiddenExamples() {
        Path a = Path.of("14-atoms/ui/One.kt");
        Path b = Path.of("14-atoms/ui/Two.kt");
        Path m = Path.of("13-molecules/budget/Plan.kt");
        Path n = Path.of("13-molecules/journal/Entry.kt");
        if (allowed(a, b) || allowed(a, m) || allowed(m, n) || !allowed(m, a))
            throw new AssertionError("依赖规则失效");
        Map<String, Set<String>> cycle = Map.of("a", Set.of("b"), "b", Set.of("a"));
        org.junit.Assert.assertThrows(AssertionError.class, () ->
            checkCycles("a", cycle, cycle.keySet(), new HashSet<>(), new ArrayDeque<>()));
    }

    public static void main(String[] args) throws IOException {
        new LayerTest().dependencies(Paths.get(args[0])).forEach((k,v) ->
            System.out.println((k+" "+String.join(" ", v)).replace(".kt","")));
    }
}
