package nexus.testkit;

import java.io.File;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Executa métodos @Test de todas as classes *Test em um diretório de classes compiladas. */
public final class Runner {
    public static void main(String[] args) throws Exception {
        int passed = 0, failed = 0;
        for (String dir : args) {
            Path root = Paths.get(dir);
            if (!Files.isDirectory(root)) continue;
            List<String> names;
            try (Stream<Path> s = Files.walk(root)) {
                names = s.filter(p -> p.toString().endsWith("Test.class"))
                         .map(p -> root.relativize(p).toString().replace(File.separatorChar, '.'))
                         .map(n -> n.substring(0, n.length() - 6)).sorted().collect(Collectors.toList());
            }
            for (String n : names) {
                Class<?> c = Class.forName(n);
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.isAnnotationPresent(Test.class)) continue;
                    m.setAccessible(true);
                    try {
                        Object o = c.getDeclaredConstructor().newInstance();
                        m.invoke(o);
                        passed++;
                    } catch (InvocationTargetException e) {
                        failed++;
                        System.out.println("FALHOU " + n + "." + m.getName() + ": " + e.getCause());
                    }
                }
            }
        }
        System.out.println("testes: " + passed + " ok, " + failed + " falharam");
        if (failed > 0) System.exit(1);
    }
}
