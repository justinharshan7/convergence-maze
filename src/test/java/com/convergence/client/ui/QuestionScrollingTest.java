package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.Assert.*;

/** The parchment artwork must stay fixed while a long riddle and hint are scrolled. */
public class QuestionScrollingTest {
    @Test public void bothParchmentRollsAndAnswerControlsStayVisibleAfterScrolling() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Dimension size : new Dimension[]{new Dimension(380, 760), new Dimension(300, 600)}) {
                QuestionPanel panel = question(size);
                JScrollPane scroll = MenuUiTest.find(panel, JScrollPane.class);
                ParchmentPanel parchment = MenuUiTest.find(panel, ParchmentPanel.class);
                WizardPortrait portrait = MenuUiTest.find(panel, WizardPortrait.class);
                assertTrue("readable text area on small windows", scroll.getViewport().getHeight() >= 100);
                Rectangle paperBounds = parchment.getBounds(), portraitBounds = portrait.getBounds();
                Rectangle input = SwingUtilities.convertRectangle(panel.answer.getParent(),
                        panel.answer.getBounds(), panel);
                BufferedImage before = render(panel);
                scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
                layoutTree(panel);
                assertTrue("long text can scroll", scroll.getViewport().getViewPosition().y > 0);
                assertEquals(paperBounds, parchment.getBounds());
                assertEquals(portraitBounds, portrait.getBounds());
                assertEquals(input, SwingUtilities.convertRectangle(panel.answer.getParent(),
                        panel.answer.getBounds(), panel));
                assertTrue(panel.getBounds().contains(input));
                assertFalse(SwingUtilities.isDescendingFrom(panel.answer, scroll));
                assertFalse(SwingUtilities.isDescendingFrom(panel.submit, scroll));
                BufferedImage after = render(panel);
                int rollHeight = Math.max(10, paperBounds.height / 12);
                samePixels(before, after, new Rectangle(paperBounds.x, paperBounds.y,
                        paperBounds.width, rollHeight));
                samePixels(before, after, new Rectangle(paperBounds.x,
                        paperBounds.y + paperBounds.height - rollHeight, paperBounds.width, rollHeight));
            }
        });
    }

    @Test public void aNewQuestionStartsAtTheTopAndHintWrappingFitsTheViewport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionPanel panel = question(new Dimension(300, 600));
            JScrollPane scroll = MenuUiTest.find(panel, JScrollPane.class);
            scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
            assertTrue(scroll.getViewport().getViewPosition().y > 0);
            assertEquals(scroll.getViewport().getExtentSize().width,
                    scroll.getViewport().getView().getWidth());
            panel.setKind("KEY");
            panel.prompt.setText("Which planet is known as the Red Planet?");
            layoutTree(panel);
            assertEquals(0, scroll.getViewport().getViewPosition().y);
        });
    }

    static QuestionPanel question(Dimension size) {
        QuestionPanel panel = new QuestionPanel();
        panel.setKind("FINAL");
        panel.prompt.setText("What has an endless supply of letters but starts empty and receives messages? "
                .repeat(4));
        panel.setHintAvailable(true);
        panel.showHint("Think of a container used to receive written correspondence. ".repeat(3));
        panel.status.setText("Shared finale: 0/3. Either player can answer.");
        panel.setSize(size);
        for (int pass = 0; pass < 5; pass++) layoutTree(panel);
        return panel;
    }

    static void layoutTree(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layoutTree(container);
        }
    }

    static BufferedImage render(QuestionPanel panel) {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(14, 30, 22)); graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        panel.paint(graphics); graphics.dispose();
        return image;
    }

    private static void samePixels(BufferedImage before, BufferedImage after, Rectangle area) {
        assertArrayEquals(before.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width),
                after.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width));
    }
}
