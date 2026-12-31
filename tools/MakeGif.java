import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadataNode;

/** Turns a folder of numbered pictures into a looping GIF: java MakeGif.java folder out.gif width delayInHundredths */
public class MakeGif {
    public static void main(String[] args) throws Exception {
        File[] files = new File(args[0]).listFiles((d, n) -> n.endsWith(".png"));
        Arrays.sort(files);
        int width = Integer.parseInt(args[2]);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        new File(args[1]).delete();
        try (var out = ImageIO.createImageOutputStream(new File(args[1]))) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            boolean first = true;
            for (File file : files) {
                BufferedImage in = ImageIO.read(file);
                BufferedImage small = new BufferedImage(width, in.getHeight() * width / in.getWidth(), BufferedImage.TYPE_INT_RGB);
                var g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(in, 0, 0, small.getWidth(), small.getHeight(), null);
                g.dispose();
                var meta = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(small), null);
                String format = meta.getNativeMetadataFormatName();
                IIOMetadataNode root = new IIOMetadataNode(format);
                IIOMetadataNode control = new IIOMetadataNode("GraphicControlExtension");
                control.setAttribute("disposalMethod", "none");
                control.setAttribute("userInputFlag", "FALSE");
                control.setAttribute("transparentColorFlag", "FALSE");
                control.setAttribute("delayTime", args[3]);
                control.setAttribute("transparentColorIndex", "0");
                root.appendChild(control);
                if (first) {
                    IIOMetadataNode list = new IIOMetadataNode("ApplicationExtensions"), loop = new IIOMetadataNode("ApplicationExtension");
                    loop.setAttribute("applicationID", "NETSCAPE");
                    loop.setAttribute("authenticationCode", "2.0");
                    loop.setUserObject(new byte[] {1, 0, 0});
                    list.appendChild(loop);
                    root.appendChild(list);
                    first = false;
                }
                meta.mergeTree(format, root);
                writer.writeToSequence(new IIOImage(small, null, meta), null);
            }
            writer.endWriteSequence();
        }
        System.out.println(args[1] + ": " + files.length + " pictures, " + new File(args[1]).length() / 1024 / 1024 + " MB");
    }
}