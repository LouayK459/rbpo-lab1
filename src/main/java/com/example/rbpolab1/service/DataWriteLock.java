package com.example.rbpolab1.service;

// A single monitor for updates that check and change related in-memory collections.
final class DataWriteLock {
    static final Object LOCK = new Object();

    private DataWriteLock() {
    }
}
