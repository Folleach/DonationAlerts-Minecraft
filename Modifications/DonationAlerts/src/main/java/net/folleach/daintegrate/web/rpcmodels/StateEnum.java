package net.folleach.daintegrate.web.rpcmodels;

public enum StateEnum {
    Undefined(0),
    ReadyToInit(1),
    Established(2);

    private final int value;

    StateEnum(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    public static StateEnum fromValue(int value) {
        for (StateEnum state : StateEnum.values()) {
            if (state.getValue() == value) {
                return state;
            }
        }
        return null;
    }
}
