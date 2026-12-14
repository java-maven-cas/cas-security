package ph.com.guanzongroup.cas.security.ui;

import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableRow;
import javafx.scene.control.TreeTableView;
import javafx.scene.input.KeyCode;
import ph.com.guanzongroup.cas.security.controller.AccessItem;
import ph.com.guanzongroup.cas.security.controller.UserAccessEditor;

/**
 * The menu tree with Allowed check boxes, shared by Position Access
 * ({@link UserAccessController}) and User Manager's access panel
 * ({@link UserAccessTabController}). The rules are in {@link UserAccessEditor}.
 */
final class AccessTree {

    private final TreeTableView<AccessItem> poTable;
    private final UserAccessEditor poEditor;
    private final Consumer<String> poWarn;
    private final Consumer<String> poInform;
    private final Runnable poChanged;

    /**
     * @param foWarn shows why a change was refused
     * @param foInform shows an information message
     * @param foChanged called after every change (refresh buttons and status)
     */
    AccessTree(TreeTableView<AccessItem> foTable, TreeTableColumn<AccessItem, String> foItem,
            TreeTableColumn<AccessItem, AccessItem> foAllowed, TreeTableColumn<AccessItem, String> foSource,
            UserAccessEditor foEditor, Consumer<String> foWarn, Consumer<String> foInform, Runnable foChanged) {
        poTable = foTable;
        poEditor = foEditor;
        poWarn = foWarn;
        poInform = foInform;
        poChanged = foChanged;
        init(foItem, foAllowed, foSource);
    }

    private void init(TreeTableColumn<AccessItem, String> foItem, TreeTableColumn<AccessItem, AccessItem> foAllowed,
            TreeTableColumn<AccessItem, String> foSource) {
        foItem.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getValue().getLabel()));
        foItem.setCellFactory(c -> new TreeTableCell<AccessItem, String>() {
            @Override
            protected void updateItem(String fsText, boolean fbEmpty) {
                super.updateItem(fsText, fbEmpty);
                AccessItem loItem = fbEmpty || getTreeTableRow() == null ? null : getTreeTableRow().getItem();
                setText(fbEmpty ? null : fsText);
                if (loItem == null) {
                    setStyle("");
                } else if (loItem.isGroup()) {
                    setStyle("-fx-font-weight: bold;");
                } else if (loItem.isAction()) {
                    setStyle("-fx-text-fill: #444444; -fx-font-style: italic;");
                } else {
                    setStyle("");
                }
            }
        });

        foAllowed.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getValue()));
        foAllowed.setCellFactory(c -> new AllowedCell());

        foSource.setCellValueFactory(c -> new ReadOnlyStringWrapper(poEditor.sourceOf(c.getValue().getValue())));

        poTable.setRowFactory(tv -> {
            TreeTableRow<AccessItem> loRow = new TreeTableRow<>();
            MenuItem loAllow = new MenuItem("Allow all under this");
            MenuItem loDeny = new MenuItem("Deny all under this");
            loAllow.setOnAction(e -> setAll(loRow.getItem(), true));
            loDeny.setOnAction(e -> setAll(loRow.getItem(), false));
            ContextMenu loMenu = new ContextMenu(loAllow, loDeny);
            loRow.itemProperty().addListener((o, ov, nv)
                    -> loRow.setContextMenu(nv != null && !nv.isAction() ? loMenu : null));
            return loRow;
        });
        poTable.setOnKeyPressed(e -> {
            TreeItem<AccessItem> loSelected = poTable.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.SPACE && loSelected != null && !loSelected.getValue().isGroup()) {
                toggle(loSelected.getValue());
                e.consume();
            }
        });
    }

    /** Check box for items, "n of m" for groups. */
    private final class AllowedCell extends TreeTableCell<AccessItem, AccessItem> {

        private final CheckBox poCheck = new CheckBox();

        AllowedCell() {
            poCheck.setOnAction(e -> {
                AccessItem loItem = getItem();
                if (loItem != null) {
                    toggle(loItem);
                }
            });
        }

        @Override
        protected void updateItem(AccessItem foItem, boolean fbEmpty) {
            super.updateItem(foItem, fbEmpty);
            if (fbEmpty || foItem == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            if (foItem.isGroup()) {
                setGraphic(null);
                if (poEditor.getMode() == UserAccessEditor.Mode.NONE) {
                    setText(null);
                } else {
                    int[] laCount = poEditor.count(foItem);
                    setText(laCount[0] + " of " + laCount[1]);
                }
                return;
            }
            setText(null);
            poCheck.setSelected(poEditor.isAllowed(foItem));
            poCheck.setDisable(!poEditor.isEditable(foItem));
            setGraphic(poCheck);
        }
    }

    private void toggle(AccessItem foItem) {
        String lsMessage = poEditor.toggle(foItem);
        if (lsMessage != null) {
            poWarn.accept(lsMessage);
        }
        poChanged.run();
    }

    private void setAll(AccessItem foItem, boolean fbAllowed) {
        if (foItem == null || poEditor.getMode() == UserAccessEditor.Mode.NONE) {
            return;
        }
        int lnRefused = poEditor.setAll(foItem, fbAllowed);
        if (lnRefused > 0) {
            poInform.accept(lnRefused + " item(s) could not be changed: you can only give access that you have yourself.");
        }
        poChanged.run();
    }

    /** Builds the tree, keeping only rows that match the filter (and their parents). */
    void show(String fsFilter) {
        String lsFilter = fsFilter == null ? "" : fsFilter.trim().toLowerCase();
        TreeItem<AccessItem> loRoot = new TreeItem<>(new AccessItem(AccessItem.Kind.GROUP, null, "", "Menu", null));
        for (AccessItem loItem : poEditor.getTree()) {
            TreeItem<AccessItem> loNode = node(loItem, lsFilter);
            if (loNode != null) {
                loRoot.getChildren().add(loNode);
            }
        }
        loRoot.setExpanded(true);
        poTable.setRoot(loRoot);
        if (!lsFilter.isEmpty()) {
            expand(true);
        }
    }

    private static TreeItem<AccessItem> node(AccessItem foItem, String fsFilter) {
        TreeItem<AccessItem> loNode = new TreeItem<>(foItem);
        boolean lbMatch = fsFilter.isEmpty() || foItem.getLabel().toLowerCase().contains(fsFilter);
        for (AccessItem loChild : foItem.getChildren()) {
            TreeItem<AccessItem> loChildNode = node(loChild, lbMatch ? "" : fsFilter);
            if (loChildNode != null) {
                loNode.getChildren().add(loChildNode);
            }
        }
        return lbMatch || !loNode.getChildren().isEmpty() ? loNode : null;
    }

    void expand(boolean fbExpand) {
        expand(poTable.getRoot(), fbExpand);
    }

    private static void expand(TreeItem<AccessItem> foNode, boolean fbExpand) {
        if (foNode == null) {
            return;
        }
        for (TreeItem<AccessItem> loChild : foNode.getChildren()) {
            loChild.setExpanded(fbExpand);
            expand(loChild, fbExpand);
        }
    }

    void refresh() {
        poTable.refresh();
    }
}
