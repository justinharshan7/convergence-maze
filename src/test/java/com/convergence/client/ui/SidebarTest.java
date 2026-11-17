package com.convergence.client.ui;

import com.convergence.client.networking.*;

import org.junit.Test;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Offscreen Swing component checks on the event thread; no live windows are opened. */
public class SidebarTest {
    private void edt(Runnable action) throws Exception { SwingUtilities.invokeAndWait(action); }

    private <T extends Component> T find(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container container) {
                T match = find(container, type);
                if (match != null) return match;
            }
        }
        return null;
    }

    private void layout(MessageHistory history) {
        history.setSize(200, 100);
        history.doLayout();
        history.getViewport().doLayout();
        history.doLayout();
    }

    @Test public void historiesAreIndependentWrappedAndKeepExactMessages() throws Exception {
        edt(() -> {
            NotificationPanel notices = new NotificationPanel();
            ChatPanel chat = new ChatPanel(text -> {}, () -> {});
            assertEquals("Notifications", ((TitledBorder) notices.getBorder()).getTitle());
            assertEquals("Team Chat", ((TitledBorder) chat.getBorder()).getTitle());
            notices.addMessage("[hint] At Choice 2, go DOWN.");
            chat.addMessage("A : This message says trap, hint and victory.");
            JTextArea noticeText = find(notices, JTextArea.class);
            JTextArea chatText = find(chat, JTextArea.class);
            assertEquals("[hint] At Choice 2, go DOWN.\n", noticeText.getText());
            assertEquals("A : This message says trap, hint and victory.\n", chatText.getText());
            for (JTextArea text : List.of(noticeText, chatText)) {
                assertTrue(text.getLineWrap()); assertTrue(text.getWrapStyleWord());
                assertFalse(text.isEditable());
            }
            assertNotSame(find(notices, JScrollPane.class), find(chat, JScrollPane.class));
            assertNull(find(notices, JTextField.class));
        });
    }

    @Test public void historyFollowsBottomButPreservesOlderReadingAndUserScroll() throws Exception {
        MessageHistory[] reference = new MessageHistory[1];
        edt(() -> {
            MessageHistory history = reference[0] = new MessageHistory();
            layout(history);
            for (int i = 0; i < 80; i++) history.addMessage("Message " + i + " for the history.");
            layout(history);
        });
        edt(() -> {
            var bar = reference[0].getVerticalScrollBar();
            assertTrue(bar.getMaximum() > bar.getVisibleAmount());
            assertEquals(bar.getMaximum() - bar.getVisibleAmount(), bar.getValue());
            bar.setValue(0);
            reference[0].addMessage("Arrived while reading older entries.");
            layout(reference[0]);
        });
        edt(() -> {
            var bar = reference[0].getVerticalScrollBar();
            assertEquals(0, bar.getValue());
            bar.setValue(bar.getMaximum());
            reference[0].addMessage("Arrived at the bottom.");
            layout(reference[0]);
        });
        edt(() -> {
            var bar = reference[0].getVerticalScrollBar();
            assertEquals(bar.getMaximum() - bar.getVisibleAmount(), bar.getValue());
            reference[0].addMessage("Reader scrolls before deferred following.");
            layout(reference[0]);
            bar.setValue(0);
        });
        edt(() -> assertEquals(0, reference[0].getVerticalScrollBar().getValue()));
    }

    @Test public void enterAndSendShareOneActionWithoutLocalChatEcho() throws Exception {
        edt(() -> {
            List<String> sent = new ArrayList<>();
            AtomicInteger done = new AtomicInteger();
            ChatPanel chat = new ChatPanel(sent::add, done::incrementAndGet);
            JTextField input = find(chat, JTextField.class);
            Container controls = (Container) ((BorderLayout) chat.getLayout())
                    .getLayoutComponent(BorderLayout.SOUTH);
            JButton send = find(controls, JButton.class);
            assertEquals("Send", send.getText());
            input.setText("  hello partner  "); input.postActionEvent();
            assertEquals("", input.getText());
            input.setText("second message"); send.doClick();
            assertEquals(List.of("hello partner", "second message"), sent);
            assertEquals(2, done.get());
            assertEquals("", find(chat, JTextArea.class).getText());
            input.setText("  "); send.doClick();
            assertEquals(2, sent.size());
            chat.addMessage("A : hello partner");
            assertEquals("A : hello partner\n", find(chat, JTextArea.class).getText());
        });
    }

    @Test public void splitKeepsWidthRatioAndUsableDragLimits() throws Exception {
        edt(() -> {
            JSplitPane sidebar = GameWindow.createSidebar(
                    new NotificationPanel(), new ChatPanel(text -> {}, () -> {}));
            assertEquals(340, sidebar.getPreferredSize().width);
            assertEquals(JSplitPane.VERTICAL_SPLIT, sidebar.getOrientation());
            assertEquals(1.0 / 3.0, sidebar.getResizeWeight(), 0.001);
            sidebar.setSize(220, 400);
            sidebar.setDividerLocation(1.0 / 3.0);
            sidebar.doLayout();
            assertEquals(131, sidebar.getTopComponent().getHeight(), 2);
            assertTrue(sidebar.getBottomComponent().getHeight() >= 120);
            assertTrue(sidebar.getMinimumDividerLocation() >= 80);
            assertTrue(sidebar.getMaximumDividerLocation() <= 400 - 120);
            int first = sidebar.getDividerLocation();
            sidebar.setDividerLocation(180); sidebar.doLayout();
            assertNotEquals(first, sidebar.getDividerLocation());
            assertEquals(220, sidebar.getWidth());
        });
    }
}
