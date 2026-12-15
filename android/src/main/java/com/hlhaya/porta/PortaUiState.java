package com.hlhaya.porta;

/** Immutable JSON snapshot. The live book and credentials never cross this boundary. */
public final class PortaUiState {
    public final boolean ready, busy;
    public final String space, json, event;
    PortaUiState(boolean ready,boolean busy,String space,String json,String event) {
        this.ready=ready; this.busy=busy; this.space=space; this.json=json; this.event=event;
    }
}
