package ph.com.guanzongroup.cas.security.ui;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableRow;
import javafx.scene.control.TreeTableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.security.controller.AccessItem;
import ph.com.guanzongroup.cas.security.controller.AccessStore;
import ph.com.guanzongroup.cas.security.controller.AccessSubject;
import ph.com.guanzongroup.cas.security.controller.UserAccessEditor;

/**
 * User Access: what a user, or a position, may open (menu items) and do
 * (screen buttons). The rules are in {@link UserAccessEditor}.
 */
public class UserAccessController implements Initializable, ScreenInterface {

    private static final Logger LOG = Logger.getLogger(UserAccessController.class.getName());
    private static final String TITLE = "User Access";

    private GRiderCAS poApp;
    private Runnable poOnClose;
    private AccessRights poRights;
    private UserAccessEditor poEditor;
    private AccessStore poStore;
    private boolean pbSwitching;

    @FXML
    private AnchorPane AnchorMain;
    @FXML
    private Label lblTitle, lblSubject, lblHint, lblStatus;
    @FXML
    private ToggleButton btnUsers, btnPositions;
    @FXML
    private TextField tfSearch, tfFilter;
    @FXML
    private Button btnSearch, btnExpand, btnCollapse, btnReset, btnUndo, btnSave, btnClose;
    @FXML
    private TreeTableView<AccessItem> ttvAccess;
    @FXML
    private TreeTableColumn<AccessItem, String> colItem, colSource;
    @FXML
    private TreeTableColumn<AccessItem, AccessItem> colAllowed;

    @Override
    public void setGRider(GRiderCAS foValue) {
        poApp = foValue;
    }

    @Override
    public void setIndustryID(String fsValue) {
        //access is the same in every industry
    }

    @Override
    public void setCompanyID(String fsValue) {
    }

    @Override
    public void setCategoryID(String fsValue) {
    }

    @Override
    public void setOnClose(Runnable foOnClose) {
        poOnClose = foOnClose;
    }

    @Override
    public boolean hasUnsavedChanges() {
        return poEditor != null && poEditor.hasChanges();
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        poRights = AccessRights.of(poApp);
        poStore = new AccessStore(poApp);
        poEditor = new UserAccessEditor(poStore, poRights);

        ToggleGroup loMode = new ToggleGroup();
        btnUsers.setToggleGroup(loMode);
        btnPositions.setToggleGroup(loMode);
        loMode.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (pbSwitching) {
                return;
            }
            if (newToggle == null) {
                oldToggle.setSelected(true); //one is always selected
            } else if (oldToggle != null) {
                switchMode(oldToggle);
            }
        });
        btnPositions.setVisible(poEditor.canEditPositions());
        btnPositions.setManaged(poEditor.canEditPositions());

        initTree();
        tfSearch.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.F3) {
                search();
                e.consume();
            }
        });
        btnSearch.setOnAction(e -> search());
        tfFilter.textProperty().addListener((o, ov, nv) -> showTree());
        btnExpand.setOnAction(e -> expand(ttvAccess.getRoot(), true));
        btnCollapse.setOnAction(e -> expand(ttvAccess.getRoot(), false));
        btnSave.setOnAction(e -> save());
        btnUndo.setOnAction(e -> {
            poEditor.undo();
            refresh();
        });
        btnReset.setOnAction(e -> resetToDefault());
        btnClose.setOnAction(e -> close());

        if (!poRights.isLoaded()) {
            lockScreen("The user access tables are not set up yet. Run cas-security's docs/security-schema.sql first.");
            return;
        }
        if (!poEditor.canEdit()) {
            lockScreen("Only a system administrator or a department head can change user access.");
            return;
        }
        try {
            poEditor.loadTree();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to load the menu.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to load the menu.");
        }
        showTree();
        refresh();
    }

    private void lockScreen(String fsWhy) {
        lblStatus.setText(fsWhy);
        tfSearch.setDisable(true);
        btnSearch.setDisable(true);
        btnUsers.setDisable(true);
        btnPositions.setDisable(true);
        refresh();
    }

    // =====================================================================
    // Choosing a user or a position
    // =====================================================================
    private void switchMode(javafx.scene.control.Toggle foPrevious) {
        if (!confirmDiscard()) {
            pbSwitching = true;
            try {
                foPrevious.setSelected(true);
            } finally {
                pbSwitching = false;
            }
            return;
        }
        poEditor.close();
        tfSearch.clear();
        tfSearch.setPromptText(btnUsers.isSelected() ? "User ID or name" : "Position ID or name");
        refresh();
        tfSearch.requestFocus();
    }

    private void search() {
        if (!confirmDiscard()) {
            return;
        }
        try {
            String lsMessage;
            if (btnUsers.isSelected()) {
                String lsUser = poStore.searchUser(tfSearch.getText(), poRights);
                if (lsUser == null) {
                    return;
                }
                lsMessage = poEditor.openUser(lsUser);
            } else {
                String lsPosition = poStore.searchPosition(tfSearch.getText());
                if (lsPosition == null) {
                    return;
                }
                lsMessage = poEditor.openPosition(lsPosition);
            }
            if (lsMessage != null) {
                ShowMessageFX.Warning(lsMessage, TITLE, null);
                return;
            }
            AccessSubject loSubject = poEditor.getSubject();
            tfSearch.setText(loSubject.getId());
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to open the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to open the access settings.");
        }
        refresh();
    }

    private boolean confirmDiscard() {
        return !poEditor.hasChanges()
                || ShowMessageFX.YesNo("The access settings have unsaved changes. Discard them?", TITLE, null);
    }

    // =====================================================================
    // Tree
    // =====================================================================
    private void initTree() {
        colItem.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getValue().getLabel()));
        colItem.setCellFactory(c -> new TreeTableCell<AccessItem, String>() {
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

        colAllowed.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getValue()));
        colAllowed.setCellFactory(c -> new AllowedCell());

        colSource.setCellValueFactory(c -> new ReadOnlyStringWrapper(poEditor.sourceOf(c.getValue().getValue())));

        ttvAccess.setRowFactory(tv -> {
            TreeTableRow<AccessItem> loRow = new TreeTableRow<>();
            MenuItem loAllow = new MenuItem("Allow all under this");
            MenuItem loDeny = new MenuItem("Deny all under this");
            loAllow.setOnAction(e -> setAll(loRow.getItem(), true));
            loDeny.setOnAction(e -> setAll(loRow.getItem(), false));
            ContextMenu loMenu = new ContextMenu(loAllow, loDeny);
            loRow.itemProperty().addListener((o, ov, nv) ->
                    loRow.setContextMenu(nv != null && !nv.isAction() ? loMenu : null));
            return loRow;
        });
        ttvAccess.setOnKeyPressed(e -> {
            TreeItem<AccessItem> loSelected = ttvAccess.getSelectionModel().getSelectedItem();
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
            ShowMessageFX.Warning(lsMessage, TITLE, null);
        }
        refresh();
    }

    private void setAll(AccessItem foItem, boolean fbAllowed) {
        if (foItem == null || poEditor.getMode() == UserAccessEditor.Mode.NONE) {
            return;
        }
        int lnRefused = poEditor.setAll(foItem, fbAllowed);
        if (lnRefused > 0) {
            ShowMessageFX.Information(lnRefused + " item(s) could not be changed: you can only give access that you have yourself.",
                    TITLE, null);
        }
        refresh();
    }

    /** Builds the tree, keeping only rows that match the filter (and their parents). */
    private void showTree() {
        String lsFilter = tfFilter.getText() == null ? "" : tfFilter.getText().trim().toLowerCase();
        TreeItem<AccessItem> loRoot = new TreeItem<>(new AccessItem(AccessItem.Kind.GROUP, null, "", "Menu", null));
        for (AccessItem loItem : poEditor.getTree()) {
            TreeItem<AccessItem> loNode = node(loItem, lsFilter);
            if (loNode != null) {
                loRoot.getChildren().add(loNode);
            }
        }
        loRoot.setExpanded(true);
        ttvAccess.setRoot(loRoot);
        if (!lsFilter.isEmpty()) {
            expand(loRoot, true);
        }
    }

    private TreeItem<AccessItem> node(AccessItem foItem, String fsFilter) {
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

    private static void expand(TreeItem<AccessItem> foNode, boolean fbExpand) {
        if (foNode == null) {
            return;
        }
        for (TreeItem<AccessItem> loChild : foNode.getChildren()) {
            loChild.setExpanded(fbExpand);
            expand(loChild, fbExpand);
        }
    }

    // =====================================================================
    // Buttons and status
    // =====================================================================
    private void save() {
        if (!poEditor.hasChanges()) {
            return;
        }
        try {
            poEditor.save();
            AccessRights.invalidate(poApp);
            ShowMessageFX.Information(poEditor.getMode() == UserAccessEditor.Mode.POSITION
                    ? "Position defaults saved. Users of this position get them at their next sign-in."
                    : "User access saved. The user gets it at their next sign-in.", TITLE, null);
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to save the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to save the access settings.");
        }
        refresh();
    }

    private void resetToDefault() {
        if (poEditor.getMode() == UserAccessEditor.Mode.NONE) {
            return;
        }
        String lsQuestion = poEditor.getMode() == UserAccessEditor.Mode.USER
                ? "Remove all of this user's own settings? The user goes back to the position default (after Save)."
                : "Clear this position's list? Its users will see no menu items unless they have their own settings (after Save).";
        if (ShowMessageFX.YesNo(lsQuestion, TITLE, null)) {
            poEditor.resetToDefault();
            refresh();
        }
    }

    private void close() {
        if (poOnClose != null) {
            poOnClose.run(); //cas-app asks first when there are unsaved changes
        } else if (confirmDiscard()) {
            ((Stage) AnchorMain.getScene().getWindow()).close();
        }
    }

    private void refresh() {
        ttvAccess.refresh();
        UserAccessEditor.Mode loMode = poEditor.getMode();
        AccessSubject loSubject = poEditor.getSubject();
        if (loMode == UserAccessEditor.Mode.USER) {
            lblSubject.setText(loSubject.getName() + " (" + loSubject.getId() + ")  ·  "
                    + blank(loSubject.getPositionName(), "no position") + "  ·  "
                    + blank(loSubject.getDepartmentName(), "no department"));
        } else if (loMode == UserAccessEditor.Mode.POSITION) {
            lblSubject.setText("Default list of position " + loSubject.getName() + " (" + loSubject.getId() + ")");
        } else {
            lblSubject.setText("");
        }
        boolean lbOpen = loMode != UserAccessEditor.Mode.NONE;
        boolean lbChanged = poEditor.hasChanges();
        btnSave.setDisable(!lbChanged);
        btnUndo.setDisable(!lbChanged);
        btnReset.setDisable(!lbOpen);
        if (poRights.isLoaded() && poEditor.canEdit()) {
            lblStatus.setText(!lbOpen ? (btnUsers.isSelected() ? "Search for a user." : "Search for a position.")
                    : lbChanged ? "Unsaved changes." : "No changes.");
        }
    }

    private static String blank(String fsValue, String fsIfBlank) {
        return fsValue == null || fsValue.isEmpty() ? fsIfBlank : fsValue;
    }
}
