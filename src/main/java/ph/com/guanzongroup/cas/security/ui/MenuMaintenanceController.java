package ph.com.guanzongroup.cas.security.ui;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenRegistry;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.security.controller.MenuDefinition;
import ph.com.guanzongroup.cas.security.controller.MenuLevels;
import ph.com.guanzongroup.cas.security.controller.MenuPlacement;
import ph.com.guanzongroup.cas.security.controller.MenuRules;
import ph.com.guanzongroup.cas.security.controller.MenuStore;

/**
 * Menu Maintenance (owner 2026-12-08): creates and changes the CAS menu
 * (groups and screens), who sees each item by default (user levels,
 * nUserRght) and where a screen shows (industry and category). System
 * administrators only: it changes what every user can open.
 *
 * <p>
 * Nothing is deleted: items and rows are deactivated. Users get the changes
 * at their next sign-in. The rules are in {@link MenuRules}, the database
 * side in {@link MenuStore}.</p>
 */
public class MenuMaintenanceController implements Initializable, ScreenInterface {

    private static final Logger LOG = Logger.getLogger(MenuMaintenanceController.class.getName());
    private static final String TITLE = "Menu Maintenance";
    private static final String SEPARATOR = " — ";
    private static final String TOP = "(top of the menu)";

    private static final int READY = 0;
    private static final int ADDNEW = 1;
    private static final int UPDATE = 2;

    private GRiderCAS poApp;
    private String psCompanyID = "";
    private Runnable poOnClose;
    private MenuStore poStore;
    private Map<String, MenuDefinition> poMenus = new LinkedHashMap<>();
    private Map<String, String> poModules = new LinkedHashMap<>();
    private Map<String, String> poIndustries = new LinkedHashMap<>();
    private Map<String, Set<String>> poModulesOn = new HashMap<>();
    /** Screen key to its FXML, of the screens the modules register. */
    private final Map<String, String> poScreens = new LinkedHashMap<>();
    /** The item shown; while editing, the working copy. */
    private MenuDefinition poItem;
    /** The item as loaded (null for a new one). */
    private MenuDefinition poBefore;
    private int pnEditMode = READY;
    private boolean pbLocked;

    @FXML
    private AnchorPane AnchorMain;
    @FXML
    private TextField tfFilter, tfCode, tfName, tfOrder, tfDescription, tfRemarks;
    @FXML
    private TreeView<MenuDefinition> tvMenu;
    @FXML
    private CheckBox chkShowInactive, chkOwnLevels;
    @FXML
    private CheckBox chkEncoder, chkSupervisor, chkBranchManager, chkAreaManager, chkDepartmentManager, chkAudit;
    @FXML
    private CheckBox chkPlaceEncoder, chkPlaceSupervisor, chkPlaceBranchManager, chkPlaceAreaManager,
            chkPlaceDepartmentManager, chkPlaceAudit;
    @FXML
    private Label lblStatus, lblCodeHint, lblLevelsNote, lblPlaceHint, lblSource;
    @FXML
    private ComboBox<String> cbParent, cbModule, cbPlaceIndustry, cbPlaceCategory, cbPlaceScreen;
    @FXML
    private RadioButton rbGroup, rbScreen;
    @FXML
    private FlowPane fpLevels, fpPlaceLevels;
    @FXML
    private VBox vbPlaces;
    @FXML
    private GridPane gpPlace;
    @FXML
    private TableView<MenuPlacement> tblPlaces;
    @FXML
    private TableColumn<MenuPlacement, String> colIndustry, colCategory, colScreen, colPlaceLevels, colPlaceStatus;
    @FXML
    private Button btnPlaceAdd, btnPlaceApply, btnPlaceStatus;
    @FXML
    private Button btnNew, btnUpdate, btnActivate, btnSave, btnCancel, btnClose;

    @Override
    public void setGRider(GRiderCAS foValue) {
        poApp = foValue;
    }

    @Override
    public void setIndustryID(String fsValue) {
        //one menu for every industry; rows pick their industry
    }

    @Override
    public void setCompanyID(String fsValue) {
        psCompanyID = fsValue == null ? "" : fsValue;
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
        return pnEditMode != READY;
    }

    // =====================================================================
    // Start
    // =====================================================================
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        poStore = new MenuStore(poApp);
        ScreenFooter.showCompany(lblSource, poApp, psCompanyID);
        //an empty hint would show as an empty pill
        for (Label loHint : new Label[]{lblCodeHint, lblPlaceHint}) {
            loHint.visibleProperty().bind(loHint.textProperty().isNotEmpty());
            loHint.managedProperty().bind(loHint.visibleProperty());
        }
        ToggleGroup loType = new ToggleGroup();
        rbGroup.setToggleGroup(loType);
        rbScreen.setToggleGroup(loType);
        loType.selectedToggleProperty().addListener((o, ov, nv) -> showPlacesPane());
        initTree();
        initPlaces();
        initButtons();
        lblCodeHint.setText("");

        AccessRights loRights = AccessRights.of(poApp);
        if (!loRights.isSystemAdmin()) {
            lock("Only a system administrator can change the menu.");
            return;
        }
        ScreenAccess.of(poApp, this)
                .action("NEW", btnNew)
                .action("UPDATE", btnUpdate)
                .action("ACTIVATE", btnActivate)
                .apply();
        try {
            poModules = poStore.modules();
            poIndustries = poStore.industries();
            poModulesOn = poStore.modulesOn();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to read the modules and industries.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to read the modules and industries.");
        }
        loadScreens();
        cbModule.setItems(FXCollections.observableArrayList(labels(poModules)));
        cbPlaceIndustry.setItems(FXCollections.observableArrayList(labels(poIndustries)));
        cbPlaceScreen.setItems(FXCollections.observableArrayList(new TreeSet<>(poScreens.keySet())));
        reload(null);
    }

    private void lock(String fsWhy) {
        pbLocked = true;
        lblLevelsNote.setText(fsWhy);
        tvMenu.setDisable(true);
        tfFilter.setDisable(true);
        for (Button loButton : new Button[]{btnNew, btnUpdate, btnActivate, btnSave, btnCancel}) {
            loButton.setVisible(false);
            loButton.setManaged(false);
        }
        setEditable(false);
    }

    /** The screens the modules register: key to FXML (the picker's list). */
    private void loadScreens() {
        poScreens.clear();
        for (ScreenEntry loEntry : ScreenRegistry.getScreens()) {
            for (String lsKey : loEntry.getKeys()) {
                poScreens.put(lsKey, loEntry.getFxml());
            }
        }
    }

    /** Reads the menu again and selects the item (null: the first). */
    private void reload(String fsSelect) {
        try {
            poMenus = poStore.loadMenus();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to read the menu.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to read the menu.");
        }
        showTree(fsSelect);
    }

    // =====================================================================
    // Tree
    // =====================================================================
    private void initTree() {
        tvMenu.setCellFactory(tv -> new TreeCell<MenuDefinition>() {
            @Override
            protected void updateItem(MenuDefinition item, boolean empty) {
                super.updateItem(item, empty);
                setStyle(null);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(item.getName() + "  (" + item.getCode() + ")" + (item.isActive() ? "" : "  · inactive"));
                String lsStyle = item.isScreen() ? "" : "-fx-font-weight: bold;";
                if (!item.isActive()) {
                    lsStyle += " -fx-text-fill: #8A9099; -fx-font-style: italic;";
                }
                setStyle(lsStyle);
                setTooltip(new Tooltip("Seen by default: " + MenuLevels.describe(item.getUserRight())));
            }
        });
        tvMenu.getSelectionModel().selectedItemProperty().addListener((o, ov, nv) -> {
            if (pnEditMode == READY && nv != null && nv.getValue() != null) {
                show(nv.getValue().copy(), false);
            }
        });
        tfFilter.textProperty().addListener((o, ov, nv) -> showTree(selectedCode()));
        chkShowInactive.selectedProperty().addListener((o, ov, nv) -> showTree(selectedCode()));
    }

    private String selectedCode() {
        TreeItem<MenuDefinition> loItem = tvMenu.getSelectionModel().getSelectedItem();
        return loItem == null || loItem.getValue() == null ? null : loItem.getValue().getCode();
    }

    private void showTree(String fsSelect) {
        String lsFilter = tfFilter.getText() == null ? "" : tfFilter.getText().trim().toLowerCase(Locale.ROOT);
        Map<String, TreeItem<MenuDefinition>> loNodes = new LinkedHashMap<>();
        for (MenuDefinition loItem : poMenus.values()) {
            loNodes.put(loItem.getCode(), new TreeItem<>(loItem));
        }
        TreeItem<MenuDefinition> loRoot = new TreeItem<>();
        for (MenuDefinition loItem : poMenus.values()) {
            TreeItem<MenuDefinition> loParent = loNodes.get(loItem.getParent());
            (loParent == null || loItem.getParent().equals(loItem.getCode()) ? loRoot : loParent)
                    .getChildren().add(loNodes.get(loItem.getCode()));
        }
        prune(loRoot, lsFilter);
        tvMenu.setRoot(loRoot);
        TreeItem<MenuDefinition> loSelect = fsSelect == null ? null : find(loRoot, fsSelect);
        if (loSelect == null && !loRoot.getChildren().isEmpty()) {
            loSelect = loRoot.getChildren().get(0);
        }
        if (loSelect != null) {
            for (TreeItem<MenuDefinition> loUp = loSelect.getParent(); loUp != null; loUp = loUp.getParent()) {
                loUp.setExpanded(true);
            }
            tvMenu.getSelectionModel().select(loSelect);
            tvMenu.scrollTo(Math.max(0, tvMenu.getRow(loSelect) - 3));
        } else {
            show(null, false);
        }
    }

    /** Keeps an item when it (or an item under it) matches the filter and the inactive switch. */
    private boolean prune(TreeItem<MenuDefinition> foNode, String fsFilter) {
        foNode.getChildren().removeIf(loChild -> !prune(loChild, fsFilter));
        MenuDefinition loItem = foNode.getValue();
        if (loItem == null) {
            return true;
        }
        boolean lbShown = chkShowInactive.isSelected() || loItem.isActive();
        boolean lbMatch = fsFilter.isEmpty()
                || loItem.getName().toLowerCase(Locale.ROOT).contains(fsFilter)
                || loItem.getCode().contains(fsFilter);
        if (!fsFilter.isEmpty() && !foNode.getChildren().isEmpty()) {
            foNode.setExpanded(true);
        }
        return lbShown && (lbMatch || !foNode.getChildren().isEmpty());
    }

    private static TreeItem<MenuDefinition> find(TreeItem<MenuDefinition> foNode, String fsCode) {
        if (foNode.getValue() != null && foNode.getValue().getCode().equals(fsCode)) {
            return foNode;
        }
        for (TreeItem<MenuDefinition> loChild : foNode.getChildren()) {
            TreeItem<MenuDefinition> loFound = find(loChild, fsCode);
            if (loFound != null) {
                return loFound;
            }
        }
        return null;
    }

    // =====================================================================
    // The item
    // =====================================================================
    /** Shows an item (null: nothing); fbEdit: the fields can be changed. */
    private void show(MenuDefinition foItem, boolean fbEdit) {
        poItem = foItem;
        cbParent.setItems(FXCollections.observableArrayList(groupChoices(foItem)));
        if (foItem == null) {
            for (TextField loField : new TextField[]{tfCode, tfName, tfOrder, tfDescription, tfRemarks}) {
                loField.clear();
            }
            cbParent.setValue(null);
            cbModule.setValue(null);
            rbGroup.setSelected(true);
            setLevels(levelBoxes(), 0);
            lblStatus.setText("");
            tblPlaces.getItems().clear();
        } else {
            tfCode.setText(foItem.getCode());
            tfName.setText(foItem.getName());
            tfOrder.setText(String.valueOf(foItem.getOrder()));
            tfDescription.setText(foItem.getDescription().equals(foItem.getName()) ? "" : foItem.getDescription());
            tfRemarks.setText(foItem.getRemarks());
            cbParent.setValue(foItem.getParent().isEmpty() ? TOP : label(foItem.getParent(), pathOf(foItem.getParent())));
            cbModule.setValue(foItem.getModule().isEmpty() ? null : label(foItem.getModule(), poModules.get(foItem.getModule())));
            (foItem.isScreen() ? rbScreen : rbGroup).setSelected(true);
            setLevels(levelBoxes(), foItem.getUserRight() == null ? 0 : foItem.getUserRight());
            lblStatus.setText(pnEditMode == ADDNEW ? "NEW" : pnEditMode == UPDATE ? "OPEN (EDITING)"
                    : foItem.isActive() ? "ACTIVE" : "INACTIVE");
            tblPlaces.setItems(FXCollections.observableArrayList(foItem.getPlacements()));
        }
        clearPlaceEditor();
        showPlacesPane();
        setEditable(fbEdit);
        refreshButtons();
    }

    private void setEditable(boolean fbEdit) {
        for (TextField loField : new TextField[]{tfName, tfOrder, tfDescription, tfRemarks}) {
            loField.setEditable(fbEdit);
        }
        tfCode.setEditable(fbEdit && pnEditMode == ADDNEW);
        cbParent.setDisable(!fbEdit);
        cbModule.setDisable(!fbEdit);
        rbGroup.setDisable(!fbEdit);
        rbScreen.setDisable(!fbEdit);
        fpLevels.setDisable(!fbEdit);
        gpPlace.setDisable(!fbEdit);
        tvMenu.setDisable(fbEdit || pbLocked);
        tfFilter.setDisable(fbEdit || pbLocked);
        chkShowInactive.setDisable(fbEdit || pbLocked);
    }

    private void showPlacesPane() {
        boolean lbScreen = rbScreen.isSelected();
        vbPlaces.setVisible(lbScreen);
        vbPlaces.setManaged(lbScreen);
    }

    private void refreshButtons() {
        boolean lbReady = pnEditMode == READY;
        boolean lbHasItem = poItem != null;
        showButton(btnNew, lbReady);
        showButton(btnUpdate, lbReady && lbHasItem);
        showButton(btnActivate, lbReady && lbHasItem);
        showButton(btnSave, !lbReady);
        showButton(btnCancel, !lbReady);
        btnActivate.setText(lbHasItem && !poItem.isActive() ? "Activate" : "Deactivate");
        if (!lbReady) {
            lblCodeHint.setText(pnEditMode == ADDNEW ? "Suggested: next after the highest code. Change it if your numbering differs." : "");
        } else {
            lblCodeHint.setText("");
        }
    }

    /** ScreenAccess keeps a denied button hidden whatever this sets. */
    private static void showButton(Button foButton, boolean fbShow) {
        foButton.setVisible(fbShow);
        foButton.setManaged(fbShow);
    }

    /** "(top of the menu)" and every active group but the item and the items under it. */
    private List<String> groupChoices(MenuDefinition foItem) {
        List<String> laChoices = new ArrayList<>();
        laChoices.add(TOP);
        for (MenuDefinition loGroup : poMenus.values()) {
            if (loGroup.isScreen() || !loGroup.isActive()) {
                continue;
            }
            if (foItem != null && isUnder(loGroup.getCode(), foItem.getCode())) {
                continue;
            }
            laChoices.add(label(loGroup.getCode(), pathOf(loGroup.getCode())));
        }
        return laChoices;
    }

    /** True when fsCode is fsAncestor or an item under it. */
    private boolean isUnder(String fsCode, String fsAncestor) {
        String lsAt = fsCode;
        for (int lnGuard = 0; lsAt != null && !lsAt.isEmpty() && lnGuard < 20; lnGuard++) {
            if (lsAt.equals(fsAncestor)) {
                return true;
            }
            MenuDefinition loAt = poMenus.get(lsAt);
            lsAt = loAt == null ? null : loAt.getParent();
        }
        return false;
    }

    /** "Purchasing › Order" for a group code. */
    private String pathOf(String fsCode) {
        List<String> laNames = new ArrayList<>();
        String lsAt = fsCode;
        for (int lnGuard = 0; lsAt != null && !lsAt.isEmpty() && lnGuard < 20; lnGuard++) {
            MenuDefinition loAt = poMenus.get(lsAt);
            if (loAt == null) {
                break;
            }
            laNames.add(0, loAt.getName());
            lsAt = loAt.getParent();
        }
        return String.join(" › ", laNames);
    }

    // =====================================================================
    // Where the screen shows
    // =====================================================================
    private void initPlaces() {
        colIndustry.setCellValueFactory(c -> new SimpleStringProperty(
                label(c.getValue().getIndustry(), poIndustries.get(c.getValue().getIndustry()))));
        colCategory.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCategory().isEmpty() ? "(blank)" : c.getValue().getCategory()));
        colScreen.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getObjectName()
                + (poScreens.containsKey(c.getValue().getObjectName()) ? "" : "  (not registered)")));
        colPlaceLevels.setCellValueFactory(c -> new SimpleStringProperty(MenuLevels.describe(c.getValue().getUserRight())));
        colPlaceStatus.setCellValueFactory(c -> new SimpleStringProperty(
                (c.getValue().isActive() ? "Active" : "Inactive") + (c.getValue().isStored() ? "" : " (new)")));
        tblPlaces.getSelectionModel().selectedItemProperty().addListener((o, ov, nv) -> showPlace(nv));
        cbPlaceIndustry.valueProperty().addListener((o, ov, nv) -> loadCategories(codeOf(nv)));
        chkOwnLevels.selectedProperty().addListener((o, ov, nv) -> fpPlaceLevels.setDisable(!nv));
        btnPlaceAdd.setOnAction(e -> addPlace());
        btnPlaceApply.setOnAction(e -> applyPlace());
        btnPlaceStatus.setOnAction(e -> switchPlace());
    }

    private void loadCategories(String fsIndustry) {
        List<String> laItems = new ArrayList<>();
        if (fsIndustry != null && !fsIndustry.isEmpty()) {
            try {
                laItems.addAll(labels(poStore.categories(fsIndustry)));
            } catch (Exception ex) {
                LOG.log(Level.WARNING, "Unable to read the categories of " + fsIndustry, ex);
            }
        }
        String lsValue = cbPlaceCategory.getValue();
        cbPlaceCategory.setItems(FXCollections.observableArrayList(laItems));
        cbPlaceCategory.setValue(lsValue);
    }

    private void showPlace(MenuPlacement foPlace) {
        if (foPlace == null) {
            clearPlaceEditor();
            return;
        }
        cbPlaceIndustry.setValue(label(foPlace.getIndustry(), poIndustries.get(foPlace.getIndustry())));
        cbPlaceCategory.setValue(foPlace.getCategory());
        cbPlaceScreen.setValue(foPlace.getObjectName());
        chkOwnLevels.setSelected(foPlace.getUserRight() != null);
        fpPlaceLevels.setDisable(foPlace.getUserRight() == null);
        setLevels(placeLevelBoxes(), foPlace.getUserRight() == null ? 0 : foPlace.getUserRight());
        //a saved row's industry and category are its key: add a new row instead
        cbPlaceIndustry.setDisable(foPlace.isStored());
        cbPlaceCategory.setDisable(foPlace.isStored());
        btnPlaceApply.setDisable(false);
        btnPlaceStatus.setDisable(false);
        btnPlaceStatus.setText(foPlace.isActive() ? (foPlace.isStored() ? "Deactivate row" : "Remove row") : "Activate row");
        lblPlaceHint.setText(foPlace.isStored() ? "Saved rows keep their industry and category." : "");
    }

    private void clearPlaceEditor() {
        tblPlaces.getSelectionModel().clearSelection();
        cbPlaceIndustry.setDisable(false);
        cbPlaceCategory.setDisable(false);
        cbPlaceIndustry.setValue(null);
        cbPlaceCategory.setValue(null);
        cbPlaceScreen.setValue(null);
        chkOwnLevels.setSelected(false);
        fpPlaceLevels.setDisable(true);
        setLevels(placeLevelBoxes(), 0);
        btnPlaceApply.setDisable(true);
        btnPlaceStatus.setDisable(true);
        btnPlaceStatus.setText("Deactivate row");
        lblPlaceHint.setText("");
    }

    private void addPlace() {
        String lsIndustry = codeOf(cbPlaceIndustry.getValue());
        String lsCategory = codeOf(cbPlaceCategory.getEditor().getText());
        if (lsIndustry.isEmpty()) {
            ShowMessageFX.Warning("Pick the industry.", TITLE, null);
            return;
        }
        MenuPlacement loOld = poItem.placement(lsIndustry, lsCategory);
        if (loOld != null) {
            ShowMessageFX.Warning("This industry and category is already listed" + (loOld.isActive() ? "." : " (inactive): select it and activate it.")
                    , TITLE, null);
            return;
        }
        MenuPlacement loPlace = new MenuPlacement();
        loPlace.setIndustry(lsIndustry);
        loPlace.setCategory(lsCategory);
        if (!readPlace(loPlace)) {
            return;
        }
        poItem.getPlacements().add(loPlace);
        tblPlaces.setItems(FXCollections.observableArrayList(poItem.getPlacements()));
        tblPlaces.getSelectionModel().select(loPlace);
    }

    private void applyPlace() {
        MenuPlacement loPlace = tblPlaces.getSelectionModel().getSelectedItem();
        if (loPlace == null) {
            return;
        }
        if (!loPlace.isStored()) {
            String lsIndustry = codeOf(cbPlaceIndustry.getValue());
            String lsCategory = codeOf(cbPlaceCategory.getEditor().getText());
            MenuPlacement loOther = poItem.placement(lsIndustry, lsCategory);
            if (loOther != null && loOther != loPlace) {
                ShowMessageFX.Warning("This industry and category is already listed.", TITLE, null);
                return;
            }
            loPlace.setIndustry(lsIndustry);
            loPlace.setCategory(lsCategory);
        }
        if (readPlace(loPlace)) {
            tblPlaces.refresh();
        }
    }

    /** Screen and levels from the editor into the row; false when something is missing. */
    private boolean readPlace(MenuPlacement foPlace) {
        String lsScreen = cbPlaceScreen.getEditor().getText() == null ? "" : cbPlaceScreen.getEditor().getText().trim();
        if (lsScreen.isEmpty()) {
            ShowMessageFX.Warning("Pick the screen it opens.", TITLE, null);
            return false;
        }
        if (!lsScreen.equals(foPlace.getObjectName())) {
            foPlace.setObjectName(lsScreen);
            if (poScreens.containsKey(lsScreen)) {
                foPlace.setFormName(poScreens.get(lsScreen));
            }
            foPlace.setCommandType(MenuPlacement.JAVA);
            foPlace.setCommand(MenuPlacement.OPEN_FORM);
        }
        if (chkOwnLevels.isSelected()) {
            int lnOld = foPlace.getUserRight() == null ? 0 : foPlace.getUserRight();
            foPlace.setUserRight(withLevels(lnOld, placeLevelBoxes()));
        } else {
            foPlace.setUserRight(null);
        }
        return true;
    }

    private void switchPlace() {
        MenuPlacement loPlace = tblPlaces.getSelectionModel().getSelectedItem();
        if (loPlace == null) {
            return;
        }
        if (!loPlace.isStored() && loPlace.isActive()) {
            poItem.getPlacements().remove(loPlace); //never saved: just dropped
        } else {
            loPlace.setActive(!loPlace.isActive());
        }
        tblPlaces.setItems(FXCollections.observableArrayList(poItem.getPlacements()));
        clearPlaceEditor();
    }

    // =====================================================================
    // Buttons and keys
    // =====================================================================
    private void initButtons() {
        btnNew.setOnAction(e -> newItem());
        btnUpdate.setOnAction(e -> updateItem());
        btnActivate.setOnAction(e -> switchItem());
        btnSave.setOnAction(e -> saveItem());
        btnCancel.setOnAction(e -> cancel());
        btnClose.setOnAction(e -> close());
        btnNew.setTooltip(new Tooltip("New item under the selected group (Ctrl+N)"));
        btnUpdate.setTooltip(new Tooltip("Ctrl+E"));
        btnSave.setTooltip(new Tooltip("Ctrl+S"));
        btnCancel.setTooltip(new Tooltip("Esc"));
        AnchorMain.addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
    }

    private void onKey(KeyEvent e) {
        Button loButton = null;
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            loButton = btnNew;
        } else if (e.isShortcutDown() && e.getCode() == KeyCode.E) {
            loButton = btnUpdate;
        } else if (e.isShortcutDown() && e.getCode() == KeyCode.S) {
            loButton = btnSave;
        } else if (e.getCode() == KeyCode.ESCAPE) {
            loButton = btnCancel;
        }
        if (loButton != null && loButton.isVisible() && !loButton.isDisabled()) {
            e.consume();
            loButton.fire();
        }
    }

    private void newItem() {
        MenuDefinition loSelected = poItem;
        MenuDefinition loItem = new MenuDefinition();
        String lsParent = loSelected == null ? "" : loSelected.isScreen() ? loSelected.getParent() : loSelected.getCode();
        loItem.setParent(lsParent);
        MenuDefinition loParent = poMenus.get(lsParent);
        loItem.setModule(loParent == null ? "" : loParent.getModule());
        int lnOrder = 0;
        for (MenuDefinition loOther : poMenus.values()) {
            if (loOther.getParent().equals(lsParent)) {
                lnOrder = Math.max(lnOrder, loOther.getOrder());
            }
        }
        loItem.setOrder(lnOrder + 1);
        loItem.setUserRight(MenuLevels.ENCODER);
        loItem.setScreen(true);
        try {
            loItem.setCode(MenuRules.nextCode(poStore.highestCode()));
        } catch (Exception ex) {
            LOG.log(Level.WARNING, "Unable to suggest a code.", ex);
        }
        poBefore = null;
        pnEditMode = ADDNEW;
        show(loItem, true);
        tfName.requestFocus();
    }

    private void updateItem() {
        if (poItem == null) {
            return;
        }
        poBefore = poMenus.get(poItem.getCode());
        poItem = poBefore.copy();
        pnEditMode = UPDATE;
        show(poItem, true);
        tfName.requestFocus();
    }

    private void cancel() {
        if (pnEditMode == READY) {
            return;
        }
        if (!ShowMessageFX.YesNo("Discard the changes?", TITLE, null)) {
            return;
        }
        String lsCode = poBefore == null ? selectedCode() : poBefore.getCode();
        pnEditMode = READY;
        poBefore = null;
        showTree(lsCode);
        if (lsCode == null) {
            show(null, false);
        }
    }

    /** Reads the fields into the working copy; false when a number is wrong. */
    private boolean readItem() {
        poItem.setCode(tfCode.getText());
        poItem.setName(tfName.getText());
        poItem.setDescription(tfDescription.getText());
        poItem.setRemarks(tfRemarks.getText());
        String lsParent = cbParent.getValue();
        poItem.setParent(lsParent == null || TOP.equals(lsParent) ? "" : codeOf(lsParent));
        poItem.setModule(codeOf(cbModule.getValue()));
        try {
            poItem.setOrder(Integer.parseInt(tfOrder.getText().trim()));
        } catch (NumberFormatException ex) {
            ShowMessageFX.Warning("The order must be a whole number.", TITLE, null);
            tfOrder.requestFocus();
            return false;
        }
        int lnOld = poItem.getUserRight() == null ? 0 : poItem.getUserRight();
        poItem.setUserRight(withLevels(lnOld, levelBoxes()));
        poItem.setScreen(rbScreen.isSelected());
        if (!poItem.isScreen()) {
            //a group opens nothing: its rows are dropped (new) or deactivated (saved)
            poItem.getPlacements().removeIf(p -> !p.isStored());
            poItem.getPlacements().forEach(p -> p.setActive(false));
        }
        return true;
    }

    private void saveItem() {
        if (pnEditMode == READY || !readItem()) {
            return;
        }
        if (save(poItem, pnEditMode == ADDNEW ? null : poBefore)) {
            pnEditMode = READY;
            String lsCode = poItem.getCode();
            poBefore = null;
            reload(lsCode);
            ShowMessageFX.Information("Menu saved. Users see the change at their next sign-in.", TITLE, null);
        }
    }

    /** Activate / Deactivate the shown item (saved at once, after asking). */
    private void switchItem() {
        MenuDefinition loBefore = poItem == null ? null : poMenus.get(poItem.getCode());
        if (loBefore == null) {
            return;
        }
        MenuDefinition loItem = loBefore.copy();
        loItem.setActive(!loBefore.isActive());
        String lsQuestion = loItem.isActive()
                ? "Activate \"" + loItem.getName() + "\"? It shows again for the users who may see it."
                : "Deactivate \"" + loItem.getName() + "\"? It no longer shows in anyone's menu (nothing is deleted).";
        if (!ShowMessageFX.YesNo(lsQuestion, TITLE, null)) {
            return;
        }
        if (save(loItem, loBefore)) {
            reload(loItem.getCode());
        }
    }

    /** Checks and saves; false when not saved. */
    private boolean save(MenuDefinition foItem, MenuDefinition foBefore) {
        boolean lbNew = foBefore == null;
        MenuRules.Check loCheck = MenuRules.check(foItem, lbNew, poMenus, poModules.keySet(), poModulesOn,
                poScreens::containsKey);
        try {
            if (lbNew && loCheck.isOk() && poStore.codeExists(foItem.getCode())) {
                loCheck.getErrors().add("Code " + foItem.getCode() + " is already used by another product's menu.");
            }
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to check the code.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to check the code.");
            return false;
        }
        if (!loCheck.isOk()) {
            ShowMessageFX.Warning(String.join("\n", loCheck.getErrors()), TITLE, "Please correct these first.");
            return false;
        }
        if (!loCheck.getWarnings().isEmpty()
                && !ShowMessageFX.YesNo(String.join("\n", loCheck.getWarnings()) + "\n\nSave anyway?", TITLE, null)) {
            return false;
        }
        try {
            poStore.save(foItem, foBefore);
            return true;
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to save menu " + foItem.getCode(), ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to save the menu item.");
            return false;
        }
    }

    private void close() {
        if (poOnClose != null) {
            poOnClose.run(); //cas-app asks first when there are unsaved changes
        } else if (pnEditMode == READY || ShowMessageFX.YesNo("Discard the changes?", TITLE, null)) {
            ((Stage) AnchorMain.getScene().getWindow()).close();
        }
    }

    // =====================================================================
    // Small helpers
    // =====================================================================
    private CheckBox[] levelBoxes() {
        return new CheckBox[]{chkEncoder, chkSupervisor, chkBranchManager, chkAreaManager, chkDepartmentManager, chkAudit};
    }

    private CheckBox[] placeLevelBoxes() {
        return new CheckBox[]{chkPlaceEncoder, chkPlaceSupervisor, chkPlaceBranchManager, chkPlaceAreaManager,
            chkPlaceDepartmentManager, chkPlaceAudit};
    }

    private static void setLevels(CheckBox[] faBoxes, int fnRight) {
        for (int lnCtr = 0; lnCtr < faBoxes.length; lnCtr++) {
            faBoxes[lnCtr].setSelected(MenuLevels.has(fnRight, MenuLevels.LEVELS[lnCtr]));
        }
    }

    /** The ticked levels, keeping bits the screen does not show (e.g. 64 / 128 of an old 255). */
    static int withLevels(int fnOld, CheckBox[] faBoxes) {
        boolean[] laTicked = new boolean[faBoxes.length];
        for (int lnCtr = 0; lnCtr < faBoxes.length; lnCtr++) {
            laTicked[lnCtr] = faBoxes[lnCtr].isSelected();
        }
        return combine(fnOld, laTicked);
    }

    static int combine(int fnOld, boolean[] faTicked) {
        int lnRight = fnOld & ~MenuLevels.ALL;
        for (int lnCtr = 0; lnCtr < faTicked.length && lnCtr < MenuLevels.LEVELS.length; lnCtr++) {
            if (faTicked[lnCtr]) {
                lnRight |= MenuLevels.LEVELS[lnCtr];
            }
        }
        return lnRight;
    }

    static String label(String fsCode, String fsName) {
        return fsName == null || fsName.isEmpty() ? fsCode : fsCode + SEPARATOR + fsName;
    }

    /** The code of a "code — name" choice (or the text itself). */
    static String codeOf(String fsChoice) {
        if (fsChoice == null) {
            return "";
        }
        int lnAt = fsChoice.indexOf(SEPARATOR);
        return (lnAt < 0 ? fsChoice : fsChoice.substring(0, lnAt)).trim();
    }

    private static List<String> labels(Map<String, String> foCodes) {
        List<String> laLabels = new ArrayList<>();
        foCodes.forEach((lsCode, lsName) -> laLabels.add(label(lsCode, lsName)));
        return laLabels;
    }
}
