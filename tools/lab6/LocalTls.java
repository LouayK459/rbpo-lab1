import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.cert.*;
import java.time.*;
import java.util.*;
import static java.nio.file.Files.*;

class LocalTls {
    // JDK 21: java tools/lab6/LocalTls.java [check]
    static final Path base = Path.of(System.getProperty("user.home"), "rbpo-lab6-private");
    static final Path rootFile = base.resolve("course-root-ca.crt"), courseStore = base.resolve("course-issuing-ca.p12");
    static final Path issued = base.resolve("issued");
    static final String source = "https://raw.githubusercontent.com/MatorinFedor/RBPO-ZIOVPO-2026/ddf620235f72577c5ac9c798151cc1509d68b4ee/files/";
    static final String rootPin = "9ad6ec24b4e618a82c4bf7e19c8af3f4e0226803a397745c9879f7dc061136df";
    static final String coursePin = "cb5a38653704edd8fa964e897efe53c49cbd1b5cc4e288f3730f92fbfc76e67f";
    // DER NameConstraints: permitted DNS localhost and IP 127.0.0.1/32.
    static final String loopbackOnly = "2.5.29.30:critical=301ba019300b82096c6f63616c686f7374300a87087f000001ffffffff";
    static final CertificateFactory x509;
    static { try { x509 = CertificateFactory.getInstance("X.509"); } catch (Exception e) { throw new ExceptionInInitializerError(e); } }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("check")) { check(issued); return; }
        boolean repair = args.length == 2 && args[0].equals("repair-card");
        require(repair || args.length == 0, "Usage: java tools/lab6/LocalTls.java [check]");
        Console io = System.console();
        require(io != null, "Start from a real PowerShell or Windows Terminal window; passwords are read without echo.");
        require(repair || !exists(issued), "An issued folder already exists; use 'check'. Your existing keys have not been changed.");
        if (!exists(base)) {
            if (base.getFileSystem().supportedFileAttributeViews().contains("posix"))
                createDirectory(base, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            else createDirectory(base);
        }
        getCourseFile(rootFile); getCourseFile(courseStore);
        var root = cert(rootFile);
        pin(root, rootPin); root.verify(root.getPublicKey()); root.checkValidity();
        System.out.println("Course root SHA-256 matches the LMS.");
        char[] coursePw = io.readPassword("Course issuing store password (from zadanie6.pdf): ");
        require(coursePw != null, "No course password entered.");
        char[] caPw = null, serverPw = null;
        Path work = null;
        try {
            KeyStore ks = store(courseStore, coursePw);
            require(ks.isKeyEntry("courseca"), "No courseca private-key entry in the supplied file.");
            var course = (X509Certificate) ks.getCertificate("courseca");
            pin(course, coursePin); course.checkValidity(); course.verify(root.getPublicKey());
            require(root.getBasicConstraints() >= 2 && course.getBasicConstraints() >= 1 && course.getKeyUsage()[5],
                    "The supplied course certificates do not permit a student CA.");
            System.out.println("Course issuing CA SHA-256 matches the LMS. Alias: courseca.");
            String id = repair ? new String(HexFormat.of().parseHex(args[1]), java.nio.charset.StandardCharsets.UTF_8) : Objects.toString(io.readLine("Full student-card number (include letters): "), "").strip();
            require(id.matches("[\\p{L}\\p{Nd}][\\p{L}\\p{Nd}-]{2,39}") && id.matches(".*\\p{Nd}.*"),
                    "Enter the FULL card number: letters, digits and hyphen only.");
            caPw = newPassword(io, "your student CA store"); serverPw = newPassword(io, "your server store");
            require(!Arrays.equals(caPw, serverPw) && !Arrays.equals(caPw, coursePw) && !Arrays.equals(serverPw, coursePw),
                    "Choose different local passwords, not the course password.");
            long remaining = Duration.between(Instant.now(), Collections.min(List.of(root.getNotAfter(),course.getNotAfter())).toInstant()).toDays() - 1;
            require(remaining >= 2, "The course certificates expire too soon. Request current files from the instructor.");
            long caLifetime = Math.min(30, remaining);
            String caDays = "" + caLifetime, leafDays = "" + Math.min(14, caLifetime - 1);
            work = createTempDirectory(base, "issuing-");
            var ca = work.resolve("student-ca.p12"); var server = work.resolve("server.p12");
            System.out.println("1/4  Generating the student CA key and its certificate request.");
            request(work, caPw, ca, "student-ca", "RBPO Local Issuer " + id, "student-ca.csr", caDays);
            System.out.println("2/4  Signing that request with the course issuing CA.");
            kt(work, coursePw, "-gencert", "-keystore", courseStore.toString(), "-alias", "courseca",
                    "-infile", "student-ca.csr", "-outfile", "student-ca.crt", "-rfc", "-validity", caDays,
                    "-ext", "BC:critical=ca:true,pathlen:0", "-ext", "KU:critical=keyCertSign,cRLSign", "-ext", loopbackOnly);
            var student = cert(work.resolve("student-ca.crt")); install(ca, caPw, "student-ca", student, course, root);
            System.out.println("3/4  Generating the localhost key and request; signing with the student CA.");
            request(work, serverPw, server, "localhost", "RBPO Local Service " + id, "localhost.csr", leafDays);
            kt(work, caPw, "-gencert", "-keystore", ca.toString(), "-alias", "student-ca",
                    "-infile", "localhost.csr", "-outfile", "localhost.crt", "-rfc", "-validity", leafDays,
                    "-ext", "BC:critical=ca:false", "-ext", "KU:critical=digitalSignature,keyEncipherment",
                    "-ext", "EKU=serverAuth", "-ext", "SAN=dns:localhost,ip:127.0.0.1");
            var leaf = cert(work.resolve("localhost.crt"));
            install(server, serverPw, "localhost", leaf, student, course, root);
            require(store(server, serverPw).getCertificateChain("localhost").length == 4, "Server store chain is incomplete.");
            write(work.resolve("course-issuing.crt"), course.getEncoded());
            System.out.println("4/4  Verifying the full path before saving.");
            check(work);
            verifyName(student, "RBPO Local Issuer " + id);
            verifyName(leaf, "RBPO Local Service " + id);
            Path backup = null;
            if (repair && exists(issued)) {
                backup = base.resolve("issued-backup-" + UUID.randomUUID());
                move(issued, backup);
                System.out.println("Previous files kept at: " + backup);
            }
            try { move(work, issued); }
            catch (IOException e) {
                if (backup != null && !exists(issued)) move(backup, issued);
                throw e;
            }
            work = null;
            System.out.println("student-ca.crt : OK");
            System.out.println("localhost.crt : OK");
            System.out.println("Saved outside Git: " + issued);
        } finally {
            Arrays.fill(coursePw, '\0'); if (caPw != null) Arrays.fill(caPw, '\0'); if (serverPw != null) Arrays.fill(serverPw, '\0');
            if (work != null) try (var files = walk(work)) {
                for (Path p : files.sorted(Comparator.reverseOrder()).toList()) deleteIfExists(p);
            }
        }
    }
    static void getCourseFile(Path file) throws Exception {
        if (exists(file)) return;
        System.out.println("Downloading course file: " + file.getFileName());
        Path temp = createTempFile(base, "download-", ".tmp");
        try {
            var conn = URI.create(source + file.getFileName()).toURL().openConnection();
            conn.setConnectTimeout(15000); conn.setReadTimeout(45000);
            try (var input = conn.getInputStream()) { copy(input, temp, StandardCopyOption.REPLACE_EXISTING); }
            move(temp, file);
        } finally { deleteIfExists(temp); }
    }
    static char[] newPassword(Console io, String what) {
        char[] p = io.readPassword("New password for %s (12+ printable ASCII characters): ", what);
        require(p != null && p.length >= 12, "The local password is too short.");
        for (char c : p) require(c >= 32 && c <= 126, "Use a password with printable ASCII characters for PKCS12.");
        char[] again = io.readPassword("Repeat password for %s: ", what);
        boolean match = Arrays.equals(p, again);
        if (again != null) Arrays.fill(again, '\0');
        require(match, "Passwords do not match."); return p;
    }
    // Use an ASCII-only keytool argument; the certificate contains a DER UTF8String.
    static String encodedName(String name) {
        byte[] b = name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        require(b.length < 256, "Certificate name too long.");
        return "0c" + (b.length >= 128 ? "81" : "") + HexFormat.of().toHexDigits((byte)b.length) + HexFormat.of().formatHex(b);
    }
    static void verifyName(X509Certificate certificate, String expected) throws Exception {
        var name = new javax.naming.ldap.LdapName(certificate.getSubjectX500Principal().getName());
        require(name.getRdns().stream().anyMatch(r -> r.getType().equalsIgnoreCase("CN") && expected.equals(r.getValue())),
                "Card number in signed certificate differs; previous keys unchanged.");
    }
    static void request(Path work, char[] pw, Path store, String alias, String cn, String csr, String days) throws Exception {
        kt(work, pw, "-genkeypair", "-keystore", store.toString(), "-alias", alias, "-keyalg", "RSA",
                "-keysize", "3072", "-dname", "CN=#" + encodedName(cn) + ",O=RBPO Lab 6", "-validity", days);
        kt(work, pw, "-certreq", "-keystore", store.toString(), "-alias", alias, "-file", csr);
    }
    static void kt(Path dir, char[] pw, String... args) throws Exception {
        String bin = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
        var cmd = new ArrayList<String>();
        cmd.add(Path.of(System.getProperty("java.home"), "bin", bin).toString());
        Collections.addAll(cmd, args);
        Collections.addAll(cmd, "-storetype", "PKCS12", "-storepass:env", "RBPO_KEYTOOL_INPUT");
        var pb = new ProcessBuilder(cmd).directory(dir.toFile()).inheritIO();
        pb.environment().put("RBPO_KEYTOOL_INPUT", new String(pw));
        require(pb.start().waitFor() == 0, "keytool failed at: " + args[0]);
    }
    static KeyStore store(Path path, char[] pw) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (var in = newInputStream(path)) { ks.load(in, pw); } return ks;
    }
    static void install(Path path, char[] pw, String alias, X509Certificate... chain) throws Exception {
        var ks = store(path, pw);
        require(chain[0].getPublicKey().equals(ks.getCertificate(alias).getPublicKey()), "Signed certificate does not match the generated key.");
        ks.setKeyEntry(alias, ks.getKey(alias, pw), pw, chain);
        try (var out = newOutputStream(path)) { ks.store(out, pw); }
    }
    static X509Certificate cert(Path path) throws Exception {
        try (var in = newInputStream(path)) { return (X509Certificate)x509.generateCertificate(in); }
    }
    static byte[] digest(X509Certificate c) throws Exception { return MessageDigest.getInstance("SHA-256").digest(c.getEncoded()); }
    static void pin(X509Certificate c, String hex) throws Exception {
        require(MessageDigest.isEqual(digest(c), HexFormat.of().parseHex(hex)), "Certificate fingerprint does not match the LMS. Stop and inspect the course files.");
    }
    static void check(Path dir) throws Exception {
        var root = cert(rootFile); var course = cert(dir.resolve("course-issuing.crt"));
        var student = cert(dir.resolve("student-ca.crt")); var leaf = cert(dir.resolve("localhost.crt"));
        pin(root, rootPin); pin(course, coursePin); root.checkValidity();
        require(student.getBasicConstraints() == 0 && student.getKeyUsage()[5] && leaf.getBasicConstraints() == -1
                && leaf.getExtendedKeyUsage().contains("1.3.6.1.5.5.7.3.1")
                && leaf.getSubjectAlternativeNames().containsAll(List.of(List.of(2,"localhost"), List.of(7,"127.0.0.1"))),
                "Unexpected CA, leaf or localhost extensions.");
        var policy = new PKIXParameters(Set.of(new TrustAnchor(root, null)));
        policy.setRevocationEnabled(false); // Offline teaching CA publishes no revocation service.
        CertPathValidator.getInstance("PKIX").validate(x509.generateCertPath(List.of(leaf, student, course)), policy);
        System.out.println("Validated: 4 certificates, root to server:");
        for (var c : List.of(root,course,student,leaf)) {
            System.out.println("  " + c.getSubjectX500Principal() + " | SHA-256 " + HexFormat.ofDelimiter(":").withUpperCase().formatHex(digest(c)));
        }
        System.out.println("Leaf SAN: localhost, 127.0.0.1 | EKU: serverAuth | Expires: " + leaf.getNotAfter().toInstant());
    }
    static void require(boolean ok, String message) { if (!ok) throw new IllegalStateException(message); }
}
