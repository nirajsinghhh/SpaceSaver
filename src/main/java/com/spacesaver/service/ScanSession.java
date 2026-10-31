package com.spacesaver.service;

import com.spacesaver.model.ScanProgress;

import java.util.concurrent.atomic.AtomicBoolean;

public final class ScanSession {

    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);
    private volatile ScanProgress progress = ScanProgress.EMPTY;

    public void cancel() {
        cancelRequested.set(true);
    }

    public boolean isCancelRequested() {
        return cancelRequested.get();
    }

    public ScanProgress progress() {
        return progress;
    }

    public void publish(ScanProgress newProgress) {
        this.progress = newProgress;
    }
}