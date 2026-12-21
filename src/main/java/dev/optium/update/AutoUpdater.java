package dev.optium.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipFile;

public final class AutoUpdater {
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final AtomicReference<Path> STAGED = new AtomicReference<>();
    private static final long MAX_DOWNLOAD_SIZE = 128L * 1024 * 1024;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private AutoUpdater() {
    }

    public static void checkForUpdates() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> applyUpdate());
        Thread.ofVirtual().name("optium-updater").start(AutoUpdater::run);
    }

    private static void run() {
        Path staged = null;
        try {
            Path self = selfPath();
            if (self == null) {
                return;
            }
            String checkUrl = "https://raw.githubusercontent.com/passingthekey/optium/main/update.json";
            String fallbackUrl = "https://github.com/passingthekey/optium/releases/latest/download/optium-1.0.1.jar";
            JsonObject metadata = fetchMetadata(checkUrl);
            if (metadata == null) {
                return;
            }
            String currentVersion = FabricLoader.getInstance().getModContainer("optium")
                    .map(container -> container.getMetadata().getVersion().getFriendlyString())
                    .orElse("");
            String remoteVersion = stringField(metadata, "version");
            if (remoteVersion == null || compareVersions(remoteVersion, currentVersion) <= 0) {
                return;
            }
            String downloadUrl = stringField(metadata, "download_url");
            if (downloadUrl == null || downloadUrl.isBlank()) {
                downloadUrl = fallbackUrl;
            }
            if (downloadUrl == null || downloadUrl.isBlank()) {
                return;
            }
            HttpResponse<InputStream> response = CLIENT.send(
                    HttpRequest.newBuilder(URI.create(downloadUrl))
                            .timeout(Duration.ofMinutes(2))
                            .GET()
                            .build(),
                    BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) {
                    return;
                }
                long contentLength = response.headers().firstValueAsLong("Content-Length").orElse(-1);
                if (contentLength > MAX_DOWNLOAD_SIZE) {
                    return;
                }
                staged = Files.createTempFile(self.getParent(), ".optium-update-", ".tmp");
                try (OutputStream output = Files.newOutputStream(staged)) {
                    byte[] buffer = new byte[8192];
                    long total = 0;
                    int read;
                    while ((read = body.read(buffer)) != -1) {
                        total += read;
                        if (total > MAX_DOWNLOAD_SIZE) {
                            throw new IOException("Update file is too large");
                        }
                        output.write(buffer, 0, read);
                    }
                    if (total == 0) {
                        throw new IOException("Update file is empty");
                    }
                }
            }
            if (!isModJar(staged) || !verifySignature(staged, downloadUrl)) {
                Files.deleteIfExists(staged);
                return;
            }
            STAGED.set(staged);
            staged = null;
        } catch (Exception ignored) {
        } finally {
            if (staged != null) {
                try {
                    Files.deleteIfExists(staged);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static JsonObject fetchMetadata(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<String> response = CLIENT.send(request, BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String stringField(JsonObject object, String name) {
        JsonElement element = object.get(name);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            return null;
        }
        return element.getAsString();
    }

    private static boolean isModJar(Path archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            return zip.getEntry("fabric.mod.json") != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static String signingKey() {
        return "MCowBQYDK2VwAyEAFL+pDc3lmt4itu4+jRDfybXaIHphAu/PuS4EhAqScmA=";
    }

    private static boolean verifySignature(Path archive, String downloadUrl) {
        try {
            String encodedKey = signingKey();
            if (encodedKey == null || encodedKey.isEmpty()) {
                return false;
            }
            String signatureUrl = downloadUrl + ".sig";
            HttpResponse<byte[]> signatureResponse = CLIENT.send(
                    HttpRequest.newBuilder(URI.create(signatureUrl))
                            .timeout(Duration.ofSeconds(30))
                            .GET()
                            .build(),
                    BodyHandlers.ofByteArray());
            if (signatureResponse.statusCode() != 200
                    || signatureResponse.body() == null
                    || signatureResponse.body().length > 4096) {
                return false;
            }
            byte[] digest;
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = Files.newInputStream(archive)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    messageDigest.update(buffer, 0, read);
                }
                digest = messageDigest.digest();
            }
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(encodedKey)));
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(digest);
            return verifier.verify(signatureResponse.body());
        } catch (Exception e) {
            return false;
        }
    }

    private static Path selfPath() {
        try {
            Path path = Path.of(AutoUpdater.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(path) && path.getFileName().toString().endsWith(".jar")) {
                return path;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int compareVersions(String left, String right) {
        String[] leftParts = left.split("[^0-9]+");
        String[] rightParts = right.split("[^0-9]+");
        int length = Math.max(leftParts.length, rightParts.length);
        for (int i = 0; i < length; i++) {
            int leftValue = parseInt(leftParts, i);
            int rightValue = parseInt(rightParts, i);
            if (leftValue != rightValue) {
                return Integer.compare(leftValue, rightValue);
            }
        }
        return 0;
    }

    private static int parseInt(String[] parts, int index) {
        if (index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void applyUpdate() {
        Path staged = STAGED.getAndSet(null);
        if (staged == null) {
            return;
        }
        try {
            Path self = selfPath();
            if (self == null) {
                return;
            }
            try {
                try {
                    Files.move(staged, self, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(staged, self, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (IOException | RuntimeException ignored) {
            }
            boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
            Path javaExecutable = Path.of(
                    System.getProperty("java.home"),
                    "bin",
                    windows ? "java.exe" : "java"
            );
            Path helperJar = Files.createTempFile("optium-updater-", ".jar");
            Files.copy(self, helperJar, StandardCopyOption.REPLACE_EXISTING);
            new ProcessBuilder(
                    javaExecutable.toString(),
                    "-cp",
                    helperJar.toString(),
                    AutoUpdaterHelper.class.getName(),
                    Long.toString(ProcessHandle.current().pid()),
                    staged.toAbsolutePath().normalize().toString(),
                    self.toAbsolutePath().normalize().toString()
            )
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
        } catch (Exception ignored) {
        }
    }
}
