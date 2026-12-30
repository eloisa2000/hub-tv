package app.hub;
import java.io.File;
import java.nio.file.Files;
/** Abre en el PC la misma pagina que abrira la TV: Local <carpeta> <pagina.html> <codigo> <puerto> <carpeta de miniaturas> */
class Local {
    public static void main(String[] a) throws Exception {
        System.out.println("puerto " + new Servidor(new File(a[0]), Files.readAllBytes(new File(a[1]).toPath()), a[2], n -> Files.readAllBytes(new File(a[4], "mini_" + n + ".jpg").toPath()), t -> System.out.println("TV: " + t)).abrir(Integer.parseInt(a[3])));
        Thread.sleep(Long.MAX_VALUE);
    }
}
