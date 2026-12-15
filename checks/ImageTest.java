import com.pocketlinux.pocket_linux.UbuntuImage;
import java.io.File;
import java.nio.file.*;
public class ImageTest {
    public static void main(String[] a) throws Exception {
        File root = new File(a[1]);
        if (!root.mkdir()) throw new Exception("use a new directory");
        UbuntuImage.extract(new File(a[0]),root,new UbuntuImage.Fs(){
            public void chmod(File f,int mode) throws Exception {
                Files.setAttribute(f.toPath(),"unix:mode",mode);
            }
            public void link(String dest,File f)throws Exception {
                Files.createSymbolicLink(f.toPath(),Paths.get(dest));
            }
            public void progress(int n){ if (n==100) System.out.println("Unpacked 100%"); }
        });
    }
}
