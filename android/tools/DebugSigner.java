import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;

// 只接受 SDK 的标准 debug 身份，不能用于签发正式版本。
public final class DebugSigner {
    public static void main(String[] args) throws Exception {
        KeyStore store = KeyStore.getInstance("JKS");
        char[] debug = "android".toCharArray();
        try (var stream = new FileInputStream(args[0])) { store.load(stream,debug); }
        PrivateKey key = (PrivateKey) store.getKey("androiddebugkey",debug);
        var certificate = (X509Certificate) store.getCertificate("androiddebugkey");
        var signer = new ApkSigner.SignerConfig.Builder("AndroidDebug",key,List.of(certificate)).build();
        var apk = new File(args[2]);
        new ApkSigner.Builder(List.of(signer)).setInputApk(new File(args[1])).setOutputApk(apk)
                .setMinSdkVersion(26).setV1SigningEnabled(false).setV2SigningEnabled(true)
                .setV3SigningEnabled(true).setV4SigningEnabled(false).build().sign();
        var result = new ApkVerifier.Builder(apk).setMinCheckedPlatformVersion(26).build().verify();
        if (!result.isVerified() || !result.isVerifiedUsingV2Scheme() ||
                !result.getSignerCertificates().contains(certificate)) {
            throw new IllegalStateException("APK verification failed: " + result.getErrors());
        }
        System.out.println("Verified Android debug APK, v2=true, v3=" + result.isVerifiedUsingV3Scheme());
    }
}
