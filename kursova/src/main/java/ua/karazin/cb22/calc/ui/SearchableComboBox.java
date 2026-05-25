package ua.karazin.cb22.calc.ui;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicComboBoxEditor;
import java.awt.Component;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * JComboBox з вбудованим пошуком за текстом.
 *
 * Ключова зміна (bug-fix): замінюємо стандартний BasicComboBoxEditor власним,
 * що перевизначає setItem() -- тепер Swing завжди показує labeler-рядок
 * (з emoji + кодом + назвою), а не item.toString(). Стандартний редактор
 * ігнорував labeler і записував toString() при кожному внутрішньому виклику
 * configureEditor(), перезатираючи наш текст.
 */
public class SearchableComboBox<T> extends JComboBox<T> {

    private final List<T> allItems = new ArrayList<>();
    private final Function<T, String> labeler;
    private final JTextField editorField;
    private volatile boolean programmatic = false;

    @SuppressWarnings("unchecked")
    public SearchableComboBox(Function<T, String> labeler) {
        if (labeler == null) throw new IllegalArgumentException("labeler must not be null");
        this.labeler = labeler;
        setEditable(true);

        // BUG-FIX: власний редактор, що у setItem() використовує labeler
        // замість item.toString(). Без цього Swing перезаписував текст
        // через BasicComboBoxEditor.setItem() при кожній зміні моделі.
        setEditor(new BasicComboBoxEditor() {
            @Override
            @SuppressWarnings("unchecked")
            public void setItem(Object anObject) {
                String text;
                if (anObject != null && allItems.contains(anObject)) {
                    text = labeler.apply((T) anObject);
                } else if (anObject != null) {
                    text = anObject.toString();
                } else {
                    text = "";
                }
                JTextField tf = (JTextField) getEditorComponent();
                if (!text.equals(tf.getText())) {
                    tf.setText(text);
                }
            }
        });
        this.editorField = (JTextField) getEditor().getEditorComponent();

        // Рендерер для елементів у popup (HTML дозволяє показувати emoji)
        setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                          int idx, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, idx, sel, focus);
                if (value != null) {
                    try {
                        setText("<html>" + labeler.apply((T) value) + "</html>");
                    } catch (ClassCastException ignored) {
                        setText(value.toString());
                    }
                }
                return this;
            }
        });

        // Вибір елемента з popup мишкою або Enter
        addItemListener(e -> {
            if (programmatic || e.getStateChange() != ItemEvent.SELECTED) return;
            Object sel = getSelectedItem();
            if (isKnown(sel)) {
                SwingUtilities.invokeLater(() -> {
                    hidePopup();
                    restoreFullModel(getSelectedItem());
                });
            }
        });

        // Введення тексту користувачем
        editorField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { scheduleFilter(); }
            @Override public void removeUpdate(DocumentEvent e)  { scheduleFilter(); }
            @Override public void changedUpdate(DocumentEvent e) {}
        });

        // Escape -- закрити popup і відновити підпис вибраного
        editorField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    restoreFullModel(getSelectedItem());
                    hidePopup();
                }
            }
        });

        // BUG-FIX: при отриманні фокусу виділяємо весь текст -- щоб введення
        // одразу замінювало підпис вибраної валюти, а не вставлялося всередину.
        editorField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                SwingUtilities.invokeLater(editorField::selectAll);
            }
        });
    }

    /** Замінює весь набір елементів; перший стає вибраним. */
    public void setItems(List<T> items) {
        allItems.clear();
        allItems.addAll(items);
        programmatic = true;
        try {
            DefaultComboBoxModel<T> model = new DefaultComboBoxModel<>();
            items.forEach(model::addElement);
            setModel(model);
            if (!items.isEmpty()) {
                super.setSelectedItem(items.get(0));
                // Власний editor.setItem() вже встановив labeler-текст
            } else {
                editorField.setText("");
            }
        } finally {
            programmatic = false;
        }
    }

    /** Програмний вибір -- оновлює модель; editor.setItem() форматує через labeler. */
    @Override
    public void setSelectedItem(Object item) {
        programmatic = true;
        try {
            super.setSelectedItem(item);
        } finally {
            programmatic = false;
        }
    }

    /**
     * Повертає T-елемент поточного вибору.
     * Якщо редактор містить не-label текст (пошуковий запит) --
     * шукає перший елемент, що містить цей текст.
     */
    @SuppressWarnings("unchecked")
    public T getSelectedTyped() {
        Object sel = getSelectedItem();
        if (isKnown(sel)) return (T) sel;

        String text = editorField.getText().trim().toLowerCase();
        if (text.isEmpty()) return null;
        for (T item : allItems) {
            if (labeler.apply(item).toLowerCase().startsWith(text)) return item;
        }
        for (T item : allItems) {
            if (labeler.apply(item).toLowerCase().contains(text)) return item;
        }
        return null;
    }

    // ----------------------------------------------------------------

    private void scheduleFilter() {
        if (programmatic) return;
        final String text = editorField.getText();
        SwingUtilities.invokeLater(() -> applyFilter(text));
    }

    private void applyFilter(String text) {
        if (programmatic) return;
        String lower = text == null ? "" : text.toLowerCase();

        programmatic = true;
        try {
            // BUG-FIX: зберігаємо поточний вибір -- після setModel() нова
            // DefaultComboBoxModel не має вибраного елемента (null).
            Object prevSel = getSelectedItem();

            DefaultComboBoxModel<T> model = new DefaultComboBoxModel<>();
            for (T item : allItems) {
                if (lower.isEmpty() || labeler.apply(item).toLowerCase().contains(lower)) {
                    model.addElement(item);
                }
            }
            setModel(model);

            // Відновлюємо вибір, якщо він є у відфільтрованому списку
            if (prevSel != null && isKnown(prevSel)) {
                for (int i = 0; i < model.getSize(); i++) {
                    if (prevSel.equals(model.getElementAt(i))) {
                        super.setSelectedItem(prevSel);
                        break;
                    }
                }
            }

            // Показуємо пошуковий текст -- має бути останнім: setSelectedItem
            // через editor.setItem() перезаписав би поле своїм labeler-рядком
            editorField.setText(text);
            if (text != null) editorField.setCaretPosition(text.length());
        } finally {
            programmatic = false;
        }

        if (text != null && !text.isEmpty()) {
            if (getItemCount() > 0 && isShowing()) {
                if (!isPopupVisible()) showPopup();
            } else if (getItemCount() == 0) {
                // BUG-FIX: при нульовому результаті popup залишався відкритим
                hidePopup();
            }
        } else {
            hidePopup();
        }
    }

    private void restoreFullModel(Object keepSelected) {
        programmatic = true;
        try {
            DefaultComboBoxModel<T> model = new DefaultComboBoxModel<>();
            allItems.forEach(model::addElement);
            setModel(model);
            if (keepSelected != null && isKnown(keepSelected)) {
                super.setSelectedItem(keepSelected);
                // editor.setItem() вже записав labeler-текст
            }
        } finally {
            programmatic = false;
        }
    }

    private boolean isKnown(Object o) {
        return o != null && allItems.contains(o);
    }
}
