package com.erp.ui.live;

import javafx.scene.control.Label;

/**
 * A red strip at the top of the window for problems with the web APIs:
 * "Cannot reach overpass-api.de...". Click it to hide it.
 * It takes no room while there is nothing to say.
 */
public final class OfflineBanner extends Label {

    public OfflineBanner() {
        setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-padding: 6 10 6 10;");
        setMaxWidth(Double.MAX_VALUE);
        setWrapText(true);
        setOnMouseClicked(e -> hide());
        hide();
    }

    public void show(String message) {
        setText(message + "   (click to hide)");
        setVisible(true);
        setManaged(true);
    }

    public void hide() {
        setVisible(false);
        setManaged(false);       // an unmanaged node takes no space in the layout
    }
}
