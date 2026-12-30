package com.ecocodelabs.hydrofixum.report;

import android.graphics.Bitmap;

import com.ecocodelabs.hydrofixum.ticket.TicketRepository;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Produces a JPEG below the Firestore photo size limit, preserving its aspect ratio. */
final class PhotoEncoder {
    private static final int MAX_DIMENSION = 1600;

    private PhotoEncoder() {
    }

    static byte[] compress(Bitmap original) throws IOException {
        if (original == null || original.isRecycled()) throw new IOException("Photo unavailable.");
        Bitmap current = original;
        try {
            int longest = Math.max(original.getWidth(), original.getHeight());
            if (longest > MAX_DIMENSION) current = resize(original, (double) MAX_DIMENSION / longest);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            while (true) {
                // First reduce JPEG quality, then reduce resolution and try high quality again.
                for (int quality = 85; quality >= 45; quality -= 10) {
                    output.reset();
                    if (!current.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        throw new IOException("Unable to encode the selected photo.");
                    }
                    if (output.size() > 0 && output.size() < TicketRepository.MAX_PHOTO_BYTES) {
                        return output.toByteArray();
                    }
                }
                if (current.getWidth() == 1 && current.getHeight() == 1) break;
                Bitmap smaller = resize(current, 0.75);
                if (current != original) current.recycle();
                current = smaller;
            }
            throw new IOException("Unable to compress photo below 300 KB.");
        } finally {
            if (current != original && !current.isRecycled()) current.recycle();
        }
    }

    private static Bitmap resize(Bitmap bitmap, double scale) {
        int width = Math.max(1, (int) (bitmap.getWidth() * scale));
        int height = Math.max(1, (int) (bitmap.getHeight() * scale));
        return Bitmap.createScaledBitmap(bitmap, width, height, true);
    }
}
