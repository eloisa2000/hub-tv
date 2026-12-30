package app.hub;
import java.io.*; import java.security.KeyStore; import java.security.cert.*; import javax.net.ssl.*;
/** Pide el clima de verdad confiando solo en los dos certificados incluidos en el APK, como hara Android 7.0. Red <x1.pem> <x2.pem> */
class Red {
    public static void main(String[] a) throws Exception {
        KeyStore k = KeyStore.getInstance(KeyStore.getDefaultType()); k.load(null);
        for (String f : a) try (InputStream in = new FileInputStream(f)) { X509Certificate c = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in); System.out.println(c.getSubjectX500Principal() + " vence " + c.getNotAfter()); k.setCertificateEntry(f, c); }
        TrustManagerFactory t = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); t.init(k);
        SSLContext s = SSLContext.getInstance("TLSv1.2"); s.init(null, t.getTrustManagers(), null); HttpsURLConnection.setDefaultSSLSocketFactory(s.getSocketFactory());
        Clima c = Clima.pedir(-38.73628, -72.59738); String[] h = Clima.horaYFecha(System.currentTimeMillis(), c);
        System.out.println("Temuco: " + c.grados + " grados, " + "tipo " + c.tipo + ", " + h[0] + ", " + h[1]);
        try { new java.net.URL("https://www.google.com/").openStream().close(); System.out.println("MAL: acepta otros certificados"); } catch (SSLException e) { System.out.println("ok: la prueba solo confia en esos dos"); }
    }
}
