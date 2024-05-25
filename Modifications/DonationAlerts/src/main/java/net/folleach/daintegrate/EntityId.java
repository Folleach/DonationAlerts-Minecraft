package net.folleach.daintegrate;

public class EntityId {
    private final String entityId;
    private final String subsystem;
    private final SubModule module;

    public EntityId(SubModule module, String entityId, String subsystem) {

        this.module = module;
        this.entityId = entityId;
        this.subsystem = subsystem;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getSubsystem() {
        return subsystem;
    }

    public SubModule getModule() {
        return module;
    }

    public String getUniqueId() {
        return module.id() + "/" + subsystem + "/" + entityId;
    }
}
