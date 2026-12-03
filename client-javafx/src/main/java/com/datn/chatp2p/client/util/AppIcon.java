package com.datn.chatp2p.client.util;

import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Icon ung dung cho cua so JavaFX (thanh tieu de, taskbar, Alt+Tab) - cung hinh voi icon cua ChatP2P.exe va
 * shortcut ({@code packaging/icon/MakeIcon.java} ve ca hai). Hop thoai co {@code initOwner} tu ke thua icon cua
 * cua so chinh; cua so khong co owner thi goi {@link #apply} rieng.
 */
public final class AppIcon {
    private static final Logger LOG = Logger.getLogger(AppIcon.class.getName());
    private static final int[] SIZES = {16, 32, 48, 64, 128, 256};
    private static List<Image> images;

    private AppIcon() {
    }

    /** Gan icon cho {@code stage}; thieu file icon thi bo qua (van dung icon mac dinh). */
    public static void apply(Stage stage) {
        if (stage != null) {
            stage.getIcons().setAll(images());
        }
    }

    private static synchronized List<Image> images() {
        if (images == null) {
            List<Image> loaded = new ArrayList<>();
            for (int size : SIZES) {
                try (InputStream in = AppIcon.class.getResourceAsStream("/icon/chatp2p-" + size + ".png")) {
                    if (in != null) {
                        loaded.add(new Image(in));
                    }
                } catch (java.io.IOException e) {
                    LOG.fine(() -> "Khong doc duoc icon " + size + " px: " + e.getMessage());
                }
            }
            images = List.copyOf(loaded);
        }
        return images;
    }
}
