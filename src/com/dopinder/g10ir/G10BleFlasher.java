package com.dopinder.g10ir;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.util.Log;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class G10BleFlasher {
    private static final String TAG = "G10IR";

    public static final UUID UUID_IR_SERVICE = UUID.fromString("d343bfc0-5a21-4f05-bc7d-af01f617b664");
    public static final UUID UUID_STARTSTOP  = UUID.fromString("d343bfc1-5a21-4f05-bc7d-af01f617b664");
    public static final UUID UUID_KEY        = UUID.fromString("d343bfc2-5a21-4f05-bc7d-af01f617b664");
    public static final UUID UUID_VALUE      = UUID.fromString("d343bfc3-5a21-4f05-bc7d-af01f617b664");

    public interface Listener {
        void onLog(String message);
        void onComplete(boolean success, String summary);
    }

    private static final class WriteOp {
        final UUID charUuid;
        final byte[] data;
        final String label;
        WriteOp(UUID u, byte[] d, String l) { charUuid = u; data = d; label = l; }
    }

    private BluetoothGatt gatt;
    private final Queue<WriteOp> queue = new ArrayDeque<>();
    private final AtomicBoolean discoveryStarted = new AtomicBoolean(false);
    private final AtomicBoolean writesStarted = new AtomicBoolean(false);
    private final AtomicBoolean finished = new AtomicBoolean(false);
    private Listener listener;
    private String actionTitle;
    private List<TvPresets.ButtonCode> buttonsToWrite;

    public void flashButtons(Context ctx, BluetoothDevice device, String title,
                             List<TvPresets.ButtonCode> buttons, Listener listener) {
        close();
        this.listener = listener;
        this.actionTitle = title;
        this.buttonsToWrite = buttons;
        this.discoveryStarted.set(false);
        this.writesStarted.set(false);
        this.finished.set(false);
        this.queue.clear();

        if (buttons == null || buttons.isEmpty()) {
            finish(false, "No buttons selected to program.");
            return;
        }

        emit("Connecting to " + safeName(device) + " (" + device.getAddress() + ")...");
        try {
            gatt = device.connectGatt(ctx, false, callback, BluetoothDevice.TRANSPORT_LE);
            if (gatt == null) {
                finish(false, "connectGatt returned null.");
            }
        } catch (SecurityException se) {
            finish(false, "Missing BLUETOOTH_CONNECT permission.");
        } catch (Exception e) {
            finish(false, "Connection failed: " + e.getMessage());
        }
    }

    public void close() {
        BluetoothGatt g = gatt;
        gatt = null;
        if (g != null) {
            try { g.disconnect(); } catch (Exception ignored) {}
            try { g.close(); } catch (Exception ignored) {}
        }
    }

    private void emit(String msg) {
        Log.i(TAG, msg);
        if (listener != null) listener.onLog(msg);
    }

    private void finish(boolean ok, String summary) {
        if (!finished.compareAndSet(false, true)) return;
        emit(summary);
        close();
        if (listener != null) listener.onComplete(ok, summary);
    }

    private static String safeName(BluetoothDevice d) {
        try {
            String n = d.getName();
            return (n == null || n.isEmpty()) ? "Unknown Remote" : n;
        } catch (SecurityException e) {
            return "Remote";
        }
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                finish(false, "BLE error (status=" + status + "). Press any button on the remote to wake it, then retry.");
                return;
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                emit("Connected. Requesting MTU...");
                try {
                    if (!g.requestMtu(512)) {
                        if (discoveryStarted.compareAndSet(false, true)) {
                            g.discoverServices();
                        }
                    }
                } catch (SecurityException se) {
                    finish(false, "Missing BLUETOOTH_CONNECT permission.");
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (!finished.get()) {
                    finish(false, "Remote disconnected before programming finished.");
                }
            }
        }

        @Override
        public void onMtuChanged(BluetoothGatt g, int mtu, int status) {
            if (!discoveryStarted.compareAndSet(false, true)) return;
            emit("MTU negotiated: " + mtu + " B. Discovering IR service...");
            try {
                g.discoverServices();
            } catch (SecurityException se) {
                finish(false, "Missing BLUETOOTH_CONNECT permission.");
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                finish(false, "Service discovery failed (status=" + status + ").");
                return;
            }
            if (!writesStarted.compareAndSet(false, true)) return;

            BluetoothGattService irSvc = g.getService(UUID_IR_SERVICE);
            if (irSvc == null) {
                finish(false, "G10 IR service not found on this device. Use Switch Remote to pick your G10 remote.");
                return;
            }

            queue.clear();
            queue.add(new WriteOp(UUID_STARTSTOP, new byte[]{0x01}, "Start IR programming"));
            for (TvPresets.ButtonCode bc : buttonsToWrite) {
                if (bc.payload == null) continue;
                byte[] keyBytes = new byte[]{
                    (byte) ((bc.keyCode >> 8) & 0xFF),
                    (byte) (bc.keyCode & 0xFF)
                };
                queue.add(new WriteOp(UUID_KEY, keyBytes, "Select " + bc.label));
                String opName = bc.payload.length == 0
                    ? "Clear " + bc.label
                    : "Write " + bc.label + " (" + bc.payload.length + " B)";
                queue.add(new WriteOp(UUID_VALUE, bc.payload, opName));
            }
            queue.add(new WriteOp(UUID_STARTSTOP, new byte[]{0x00}, "Finish IR programming"));
            runNextWrite(g);
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                finish(false, "Write failed (status=" + status + ").");
                return;
            }
            runNextWrite(g);
        }
    };

    private void runNextWrite(BluetoothGatt g) {
        WriteOp op = queue.poll();
        if (op == null) {
            finish(true, "Done! " + actionTitle);
            return;
        }
        BluetoothGattService svc = g.getService(UUID_IR_SERVICE);
        if (svc == null) {
            finish(false, "IR service lost.");
            return;
        }
        BluetoothGattCharacteristic ch = svc.getCharacteristic(op.charUuid);
        if (ch == null) {
            finish(false, "Characteristic missing: " + op.charUuid);
            return;
        }
        emit("• " + op.label);
        try {
            int res = g.writeCharacteristic(ch, op.data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            if (res != 0) {
                finish(false, "writeCharacteristic error " + res + " on " + op.label);
            }
        } catch (SecurityException se) {
            finish(false, "Missing BLUETOOTH_CONNECT permission.");
        }
    }
}
