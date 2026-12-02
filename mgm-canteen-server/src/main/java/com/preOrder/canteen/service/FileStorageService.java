
package com.preOrder.canteen.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.preOrder.canteen.exception.BadRequestException;

@Service
public class FileStorageService {

    private static final long MAX_BYTES = 3L * 1024 * 1024;

    private final Cloudinary cloudinary;

    public FileStorageService(
            @Value("${CLOUDINARY_CLOUD_NAME}") String cloudName,
            @Value("${CLOUDINARY_API_KEY}") String apiKey,
            @Value("${CLOUDINARY_API_SECRET}") String apiSecret) {

        this.cloudinary = new Cloudinary(
            ObjectUtils.asMap(
                "cloud_name", cloudName,
                "api_key", apiKey,
                "api_secret", apiSecret,
                "secure", true
            )
        );
    }

    public String storeImage(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please choose an image file");
        }

        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException(
                "Image must be 3 MB or smaller");
        }

        try (InputStream in = file.getInputStream()) {

            String extension = detectExtension(in.readNBytes(12));

            if (extension == null) {
                throw new BadRequestException(
                    "Only JPG, PNG, WEBP or GIF images are allowed");
            }

            Map<?, ?> result = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                    "folder", "mgm-canteen/foods",
                    "resource_type", "image"
                )
            );

            return result.get("secure_url").toString();

        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(
                "Could not upload image to Cloudinary", e);
        }
    }

    private String detectExtension(byte[] h) {

        if (h.length >= 3 &&
            (h[0] & 0xFF) == 0xFF &&
            (h[1] & 0xFF) == 0xD8 &&
            (h[2] & 0xFF) == 0xFF) {
            return "jpg";
        }

        if (h.length >= 4 &&
            (h[0] & 0xFF) == 0x89 &&
            h[1] == 'P' && h[2] == 'N' && h[3] == 'G') {
            return "png";
        }

        if (h.length >= 4 &&
            new String(h, 0, 4, StandardCharsets.US_ASCII)
                .equals("GIF8")) {
            return "gif";
        }

        if (h.length >= 12 &&
            new String(h, 0, 4, StandardCharsets.US_ASCII)
                .equals("RIFF") &&
            new String(h, 8, 4, StandardCharsets.US_ASCII)
                .equals("WEBP")) {
            return "webp";
        }

        return null;
    }
}
