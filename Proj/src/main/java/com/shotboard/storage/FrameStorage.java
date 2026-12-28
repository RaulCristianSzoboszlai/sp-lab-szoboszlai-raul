package com.shotboard.storage;

import com.mongodb.MongoException;
import com.mongodb.client.gridfs.model.GridFSFile;
import com.shotboard.controllers.BadRequestException;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.gridfs.GridFsCriteria.whereFilename;

/**
 * Saves the storyboard frames (PNG / JPG) in MongoDB GridFS, in the same database as the movies, so all the data
 * is on the database server and nothing on the disk of the application: the metadata of an image is a document in
 * {@code fs.files}, its bytes are split in the documents of {@code fs.chunks}.
 * The shot keeps only the generated filename ({@code shot-<id>.png|jpg}); the name sent by the client is never used.
 */
@Component
public class FrameStorage {

    private static final Logger log = LoggerFactory.getLogger(FrameStorage.class);

    private static final Pattern FILENAME = Pattern.compile("shot-\\d+\\.(png|jpg)");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final GridFsOperations gridFs;

    public FrameStorage(GridFsOperations gridFs) {
        this.gridFs = gridFs;
    }

    /**
     * Validates the uploaded image and saves it as {@code shot-<shotId>.png|jpg}, replacing an older image with the same name.
     *
     * @return the filename to store in the shot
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
        // GridFS keeps several files with the same name: the older ones are removed only after the new one is
        // completely stored, so a failed upload does not lose the current image
        List<ObjectId> replaced = gridFs.find(byName(filename)).map(GridFSFile::getObjectId).into(new ArrayList<>());
        try (InputStream in = file.getInputStream()) {
            gridFs.store(in, filename, contentTypeOf(filename));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save the storyboard frame", e);
        }
        if (!replaced.isEmpty()) {
            deleteQuietly(Query.query(where("_id").in(replaced)), filename);
        }
        return filename;
    }

    /**
     * A lazy {@link FrameImageProxy} for the stored image: only its metadata is read, not the bytes.
     */
    public FrameImageProxy load(String filename) {
        if (!isValid(filename)) {
            throw new IllegalStateException("Invalid storyboard frame filename: " + filename);
        }
        Query newest = byName(filename).with(Sort.by(Sort.Direction.DESC, "uploadDate", "_id"));
        return new FrameImageProxy(filename, gridFs.findOne(newest), gridFs);
    }

    public boolean exists(String filename) {
        return isValid(filename) && gridFs.findOne(byName(filename)) != null;
    }

    /**
     * Deletes the image; missing images and null names are ignored.
     */
    public void delete(String filename) {
        if (isValid(filename)) {
            deleteQuietly(byName(filename), filename);
        }
    }

    /**
     * The shot is already saved or deleted when its old image is removed, so a failure must not fail the request:
     * an orphan image is harmless.
     */
    private void deleteQuietly(Query query, String filename) {
        try {
            gridFs.delete(query);
        } catch (MongoException | DataAccessException e) {
            log.warn("Could not delete the old storyboard frame {}", filename, e);
        }
    }

    static String contentTypeOf(String filename) {
        return filename.endsWith(".png") ? "image/png" : "image/jpeg";
    }

    private static boolean isValid(String filename) {
        return filename != null && FILENAME.matcher(filename).matches();
    }

    private static Query byName(String filename) {
        return Query.query(whereFilename().is(filename));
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
