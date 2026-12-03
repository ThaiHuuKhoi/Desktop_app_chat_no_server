import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Ve icon ung dung Chat P2P (bong bong chat co o khoa tren nen chuyen mau) va ghi ra
 * chatp2p.ico (16-256 px, moi co 1 anh PNG) + chatp2p-256.png de xem truoc.
 *
 * <p>Chay: {@code java packaging/icon/MakeIcon.java packaging/icon client-javafx/src/main/resources/icon}
 * - doi so thu 2 (khong bat buoc): thu muc ghi them chatp2p-16..256.png lam icon cua so JavaFX.
 */
public class MakeIcon {

    private static final int[] SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    /** Cac co icon cua so JavaFX - Windows chon co hop voi thanh tieu de / taskbar / Alt+Tab. */
    private static final int[] WINDOW_SIZES = {16, 32, 48, 64, 128, 256};

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : ".");
        Files.createDirectories(out);
        if (args.length > 1) {
            Path windowIcons = Path.of(args[1]);
            Files.createDirectories(windowIcons);
            for (int size : WINDOW_SIZES) {
                ImageIO.write(draw(size), "png", windowIcons.resolve("chatp2p-" + size + ".png").toFile());
            }
        }
        List<byte[]> pngs = new ArrayList<>();
        for (int size : SIZES) {
            BufferedImage image = draw(size);
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            pngs.add(png.toByteArray());
            if (size == 256) {
                ImageIO.write(image, "png", out.resolve("chatp2p-256.png").toFile());
            }
        }
        writeIco(out.resolve("chatp2p.ico"), pngs);
        System.out.println("Da ghi " + out.resolve("chatp2p.ico") + " (" + SIZES.length + " co)");
    }

    /** Ve tren luoi 256 don vi roi thu nho, de moi co cung ti le. */
    static BufferedImage draw(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = size / 256.0;
        g.scale(s, s);

        // Nen: vuong bo goc, chuyen mau cheo cham -> xanh ngoc
        RoundRectangle2D background = new RoundRectangle2D.Double(8, 8, 240, 240, 56, 56);
        g.setPaint(new GradientPaint(8, 8, new Color(0x4F46E5), 248, 248, new Color(0x06B6D4)));
        g.fill(background);

        // Bong bong chat trang, duoi bong bong o goc trai duoi
        boolean tiny = size <= 24;
        RoundRectangle2D bubbleBody = new RoundRectangle2D.Double(44, 52, 168, 128, 48, 48);
        Path2D tail = new Path2D.Double();
        tail.moveTo(76, 168);
        tail.lineTo(62, 212);
        tail.lineTo(118, 176);
        tail.closePath();
        Area bubble = new Area(bubbleBody);
        bubble.add(new Area(tail));
        g.setColor(Color.WHITE);
        g.fill(bubble);

        // O khoa ben trong bong bong
        Color lockColor = new Color(0x4338CA);
        g.setColor(lockColor);
        double shackleStroke = tiny ? 20 : 14;
        g.setStroke(new BasicStroke((float) shackleStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(104, 118);
        shackle.lineTo(104, 100);
        shackle.curveTo(104, 76, 152, 76, 152, 100);
        shackle.lineTo(152, 118);
        g.draw(shackle);
        g.fill(new RoundRectangle2D.Double(90, 112, 76, 54, 14, 14));
        if (!tiny) { // lo khoa - bo o co rat nho cho do roi
            g.setColor(Color.WHITE);
            g.fill(new java.awt.geom.Ellipse2D.Double(121, 129, 14, 14));
            g.fill(new RoundRectangle2D.Double(124.5, 136, 7, 18, 4, 4));
        }
        g.dispose();
        return image;
    }

    /** ICO chua anh PNG (Windows Vista tro len doc duoc moi co). */
    static void writeIco(Path file, List<byte[]> pngs) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(file.toFile()))) {
            ByteBuffer header = ByteBuffer.allocate(6 + 16 * pngs.size()).order(ByteOrder.LITTLE_ENDIAN);
            header.putShort((short) 0).putShort((short) 1).putShort((short) pngs.size());
            int offset = 6 + 16 * pngs.size();
            for (int i = 0; i < pngs.size(); i++) {
                int size = SIZES[i];
                header.put((byte) (size >= 256 ? 0 : size)).put((byte) (size >= 256 ? 0 : size));
                header.put((byte) 0).put((byte) 0);          // so mau, du tru
                header.putShort((short) 1).putShort((short) 32); // planes, bit/pixel
                header.putInt(pngs.get(i).length).putInt(offset);
                offset += pngs.get(i).length;
            }
            out.write(header.array());
            for (byte[] png : pngs) {
                out.write(png);
            }
        }
    }
}
