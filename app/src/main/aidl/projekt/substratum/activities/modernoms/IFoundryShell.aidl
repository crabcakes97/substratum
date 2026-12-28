package projekt.substratum.activities.modernoms;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
interface IFoundryShell {
    Bundle execute(String command, in ParcelFileDescriptor input, int timeout) = 1;
    void destroy() = 16777114;
}
