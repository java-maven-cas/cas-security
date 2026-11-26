package ph.com.guanzongroup.cas.security.controller;

/** The user or position whose access is being edited. */
public final class AccessSubject {

    private final String psId;
    private final String psName;
    private final String psPositionId;
    private final String psPositionName;
    private final String psDepartmentId;
    private final String psDepartmentName;
    private final int pnUserLevel;

    public AccessSubject(String fsId, String fsName, String fsPositionId, String fsPositionName,
            String fsDepartmentId, String fsDepartmentName, int fnUserLevel) {
        psId = nvl(fsId);
        psName = nvl(fsName);
        psPositionId = nvl(fsPositionId);
        psPositionName = nvl(fsPositionName);
        psDepartmentId = nvl(fsDepartmentId);
        psDepartmentName = nvl(fsDepartmentName);
        pnUserLevel = fnUserLevel;
    }

    /** A position (template) subject. */
    public static AccessSubject position(String fsPositionId, String fsPositionName) {
        return new AccessSubject(fsPositionId, fsPositionName, fsPositionId, fsPositionName, "", "", 0);
    }

    /** User ID, or position ID for a position. */
    public String getId() {
        return psId;
    }

    public String getName() {
        return psName;
    }

    public String getPositionId() {
        return psPositionId;
    }

    public String getPositionName() {
        return psPositionName;
    }

    public String getDepartmentId() {
        return psDepartmentId;
    }

    public String getDepartmentName() {
        return psDepartmentName;
    }

    public int getUserLevel() {
        return pnUserLevel;
    }

    private static String nvl(String fsValue) {
        return fsValue == null ? "" : fsValue.trim();
    }
}
