package ph.com.guanzongroup.cas.security.ui;

/**
 * Position Access: the default menu list of a position (administrators only).
 * A user's own access is edited in User Manager's access panel (owner's
 * decision 2026-12-08: User Access merged into User Manager, position
 * defaults kept as their own item).
 */
public class PositionAccessController extends UserAccessController {

    @Override
    protected boolean isPositionsOnly() {
        return true;
    }
}
