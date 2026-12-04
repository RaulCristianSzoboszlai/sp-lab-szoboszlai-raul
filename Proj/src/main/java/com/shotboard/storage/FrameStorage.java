package com.shotboard.storage;

import com.shotboard.controllers.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Saves the storyboard frames (PNG / JPG) on disk, in the folder configured by {@code shotboard.upload-dir}.
 * The database keeps only the generated filename ({@code shot-<id>.png|jpg}); the name sent by the client
 * is never used for the path, so a malicious name cannot write outside the folder.
 */
@Component
public class FrameStorage {

    private static final Pattern FILENAME = Pattern.compile("shot-\\d+\\.(png|jpg)");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final Path root;

    public FrameStorage(@Value("${shotboard.upload-dir}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create the upload folder " + root, e);
        }
    }

    public Path getRoot() {
        return root;
    }

    /**
     * Validates the uploaded image and saves it as {@code shot-<shotId>.png|jpg}, replacing an older file with the same name.
     *
     * @return the filename to store in the Shot entity
     */
    public String save(long shotId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("The storyboard frame file is empty");
        }
        String declaredType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!declaredType.isEmpty() && !declaredType.equals("image/png") && !declaredType.equals("image/jpeg")) {
            throw new BadRequestException("Only PNG or JPG images are accepted");
        }
        String extension = detectExtension(file);
        String filename = "shot-" + shotId + "." + extension;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save the storyboard frame", e);
        }
        return filename;
    }

    /**
     * A lazy {@link FrameImageProxy} for the stored file; nothing is read from disk yet.
     */
    public FrameImageProxy load(String filename) {
        return new FrameImageProxy(resolve(filename));
    }

    /**
     * Deletes the file; missing files and null names are ignored.
     */
    public void delete(String filename) {
        if (filename == null || !FILENAME.matcher(filename).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(filename));
        } catch (IOException e) {
            // the shot is already deleted from the database; an orphan file is harmless
        }
    }

    static String contentTypeOf(String filename) {
        return filename.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    private Path resolve(String filename) {
        if (filename == null || !FILENAME.matcher(filename).matches()) {
            throw new IllegalStateException("Invalid storyboard frame filename: " + filename);
        }
        return root.resolve(filename);
    }

    /**
     * Checks the first bytes of the file (the "magic number"), so a renamed text file is not accepted as an image.
     */
    private static String detectExtension(MultipartFile file) {
        byte[] header = new byte[PNG_SIGNATURE.length];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(header, 0, header.length);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the storyboard frame", e);
        }
        if (read >= PNG_SIGNATURE.length && Arrays.equals(header, PNG_SIGNATURE)) {
            return "png";
        }
        if (read >= JPEG_SIGNATURE.length && Arrays.equals(Arrays.copyOf(header, JPEG_SIGNATURE.length), JPEG_SIGNATURE)) {
            return "jpg";
        }
        throw new BadRequestException("Only PNG or JPG images are accepted");
    }
}
