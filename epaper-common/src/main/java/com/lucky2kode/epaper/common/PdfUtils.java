package com.lucky2kode.epaper.common;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

public class PdfUtils {

    public static void createCombinedPdf(List<File> imageFiles, String outputPath) {
        if (imageFiles.isEmpty()) {
            System.err.println("[pdf] No images available – PDF not created.");
            return;
        }

        System.out.println("[pdf] Building PDF with " + imageFiles.size() + " pages…");

        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < imageFiles.size(); i++) {
                File imgFile = imageFiles.get(i);
                System.out.printf("[pdf] Adding page %d: %s%n", i + 1, imgFile.getName());

                try {
                    BufferedImage bimg = ImageIO.read(imgFile);
                    if (bimg == null) {
                        System.err.println("[pdf]   Cannot read image, skipping: " + imgFile.getName());
                        continue;
                    }

                    float w = bimg.getWidth();
                    float h = bimg.getHeight();
                    PDPage page = new PDPage(new PDRectangle(w, h));
                    doc.addPage(page);

                    PDImageXObject pdImg = PDImageXObject.createFromFile(imgFile.getAbsolutePath(), doc);
                    try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                        cs.drawImage(pdImg, 0, 0, w, h);
                    }
                } catch (Exception e) {
                    System.err.println("[pdf]   Error adding page " + imgFile.getName() + ": " + e.getMessage());
                }
            }

            doc.save(outputPath);
            System.out.println("[pdf] Saved → " + outputPath);
        } catch (Exception e) {
            System.err.println("[pdf] Fatal error: " + e.getMessage());
        }
    }
}
