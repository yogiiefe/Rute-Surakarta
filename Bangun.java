import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import javax.tools.ToolProvider;

/** Kompilasi dan kemas aplikasi dengan JDK bawaan, tanpa mengunduh dependensi. */
public class Bangun {
    static List<Path> files(Path dir) throws IOException {
        try (var s=Files.walk(dir)) { return s.filter(Files::isRegularFile).sorted().toList(); }
    }
    static void compile(Path output, String... sources) throws IOException {
        Files.createDirectories(output);
        var args=new ArrayList<>(List.of("--release","17","-encoding","UTF-8","-d",output.toString()));
        for (String src:sources) for (var p:files(Path.of(src)))
            if (p.toString().endsWith(".java")) args.add(p.toString());
        var compiler=ToolProvider.getSystemJavaCompiler();
        if (compiler==null) throw new IllegalStateException("Bangun proyek dengan JDK 17 atau yang lebih baru.");
        if (compiler.run(null,null,null,args.toArray(String[]::new))!=0) throw new IllegalStateException("Kompilasi gagal.");
    }
    public static void main(String[] args) throws Exception {
        Path tmp=Files.createTempDirectory(Path.of(".").toAbsolutePath().normalize(),"build-rute-");
        try {
            Path classes=tmp.resolve("classes");
            compile(classes,"src");
            var manifest=new Manifest();
            manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION,"1.0");
            manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS,"solo.Main");
            Path jar=tmp.resolve("Rute-Surakarta.jar");
            try (var out=new JarOutputStream(Files.newOutputStream(jar),manifest)) {
                for (Path base:List.of(classes,Path.of("resources"))) for (Path p:files(base)) {
                    var entry=new JarEntry(base.relativize(p).toString().replace(File.separatorChar,'/'));
                    entry.setTime(0); out.putNextEntry(entry); Files.copy(p,out); out.closeEntry();
                }
            }
            if (args.length>0 && args[0].equals("uji")) {
                Path tests=tmp.resolve("tests");
                compile(tests,"src","test");
                String java=Path.of(System.getProperty("java.home"),"bin","java").toString();
                var cmd=new ArrayList<>(List.of(java,"-Djava.awt.headless=true","-cp",jar+File.pathSeparator+tests,"solo.Verifikasi"));
                cmd.addAll(Arrays.asList(args).subList(1,args.length));
                if (new ProcessBuilder(cmd).inheritIO().start().waitFor()!=0) throw new IllegalStateException("Pengujian gagal.");
            }
            Files.copy(jar,Path.of("Rute-Surakarta.jar"),StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Siap: Rute-Surakarta.jar");
        } finally {
            try (var all=Files.walk(tmp)) {
                for (Path p:all.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
    }
}

