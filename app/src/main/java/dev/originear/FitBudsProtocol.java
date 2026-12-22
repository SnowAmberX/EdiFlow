package dev.originear;

final class FitBudsProtocol {
    static final int UNKNOWN_AMBIENT = -99;
    private static final int APP = 0xEC;
    private static final int MODE_SLOT = 0x1B;
    private static final int HEADER_SIZE = 5;
    private static final int FRAME_OVERHEAD = HEADER_SIZE + 1;
    private static final int MAX_PAYLOAD = 64;

    private FitBudsProtocol() {}

    enum Query {
        BATTERY(0xF2), MODE(0xCC), SCENE(0x08), QUALITY(0xD5),
        LEFT_DOUBLE(0xF0, 1), LEFT_TRIPLE(0xF0, 3), LEFT_HOLD(0xF0, 8),
        RIGHT_DOUBLE(0xF0, 2), RIGHT_TRIPLE(0xF0, 4), RIGHT_HOLD(0xF0, 9);

        final int command;
        final int gestureId;

        Query(int command) {
            this(command, 0);
        }

        Query(int command, int gestureId) {
            this.command = command;
            this.gestureId = gestureId;
        }

        int bit() {
            return 1 << ordinal();
        }

        byte[] packet() {
            return gestureId == 0
                    ? FitBudsProtocol.packet(command) : FitBudsProtocol.packet(command, gestureId);
        }
    }

    static Query touchQuery(int gestureId) {
        switch (gestureId) {
            case 1: return Query.LEFT_DOUBLE;
            case 3: return Query.LEFT_TRIPLE;
            case 8: return Query.LEFT_HOLD;
            case 2: return Query.RIGHT_DOUBLE;
            case 4: return Query.RIGHT_TRIPLE;
            case 9: return Query.RIGHT_HOLD;
            default: return null;
        }
    }

    static byte[] setMode(int mode) {
        if (mode < 1 || mode > 6) {
            throw new IllegalArgumentException("Invalid noise mode");
        }
        return packet(0xC1, MODE_SLOT, mode);
    }

    static byte[] setAmbient(int db) {
        if (db < -3 || db > 3) {
            throw new IllegalArgumentException("Invalid ambient level");
        }
        return packet(0xC1, MODE_SLOT, 5, db + 6);
    }

    static byte[] setScene(int scene) {
        if (scene < 0 || scene > 2) {
            throw new IllegalArgumentException("Invalid scene");
        }
        return packet(0x09, scene);
    }

    static byte[] setQuality(int quality) {
        if (quality < 0 || quality > 4) {
            throw new IllegalArgumentException("Invalid quality");
        }
        return packet(0xC4, quality);
    }

    static byte[] setTouch(int gestureId, int function) {
        if (touchQuery(gestureId) == null || function < 1 || function > 9) {
            throw new IllegalArgumentException("Invalid touch assignment");
        }
        return packet(0xF1, gestureId, function);
    }

    private static byte[] packet(int command, int... payload) {
        byte[] bytes = new byte[FRAME_OVERHEAD + payload.length];
        bytes[0] = (byte) 0xAA;
        bytes[1] = (byte) APP;
        bytes[2] = (byte) command;
        bytes[4] = (byte) payload.length;
        for (int i = 0; i < payload.length; i++) {
            bytes[HEADER_SIZE + i] = (byte) payload[i];
        }
        bytes[bytes.length - 1] = (byte) checksum(bytes, bytes.length - 1);
        return bytes;
    }

    private static int checksum(byte[] bytes, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += unsigned(bytes[i]);
        }
        return sum & 0xFF;
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }

    interface Receiver {
        void accept(Report report);
    }

    static final class Report {
        final Query query;
        final int value, secondary, caseLevel, caseState;

        Report(Query query, int value) {
            this(query, value, -1, -1, -1);
        }

        Report(Query query, int value, int secondary, int caseLevel, int caseState) {
            this.query = query;
            this.value = value;
            this.secondary = secondary;
            this.caseLevel = caseLevel;
            this.caseState = caseState;
        }
    }

    static final class Decoder {
        private final byte[] frame = new byte[FRAME_OVERHEAD + MAX_PAYLOAD];
        private int size;

        void receive(byte[] input, int count, Receiver receiver) {
            for (int i = 0; i < count; i++) {
                frame[size++] = input[i];
                decode(receiver);
            }
        }

        private void decode(Receiver receiver) {
            while (size > 0) {
                int header = unsigned(frame[0]);
                if (header != 0xBB && header != 0xCC) {
                    discard(1);
                    continue;
                }
                if (size < 2) {
                    return;
                }
                if (unsigned(frame[1]) != APP) {
                    discard(1);
                    continue;
                }
                if (size < HEADER_SIZE) {
                    return;
                }
                int length = (unsigned(frame[3]) << 8) | unsigned(frame[4]);
                int command = unsigned(frame[2]);
                if (!validLength(command, length)) {
                    discard(1);
                    continue;
                }
                int total = FRAME_OVERHEAD + length;
                if (size < total) {
                    return;
                }
                if (checksum(frame, total - 1) != unsigned(frame[total - 1])) {
                    discard(1);
                    continue;
                }
                Report report = readReport(command, length);
                if (report != null) {
                    receiver.accept(report);
                }
                discard(total);
            }
        }

        private boolean validLength(int command, int length) {
            switch (command) {
                case 0xF2:
                    return length == 6;
                case 0xCC:
                    return length == 2 || length == 3;
                case 0x08:
                    return length == 1 || length == 2;
                case 0xD5:
                    return length == 1;
                case 0xF0:
                    return length >= 2 && length <= MAX_PAYLOAD;
                default:
                    // Skip intact unrelated frames, including acknowledgments for 0xC1 and 0x09.
                    return length <= MAX_PAYLOAD;
            }
        }

        private Report readReport(int command, int length) {
            switch (command) {
                case 0xF2:
                    int mask = unsigned(frame[5]);
                    int left = unsigned(frame[6]);
                    int right = unsigned(frame[7]);
                    int caseLevel = unsigned(frame[8]);
                    int caseState = unsigned(frame[9]);
                    if (left > 100 || right > 100) {
                        return null;
                    }
                    boolean caseOnline = caseState == 1 || caseState == 2;
                    return new Report(Query.BATTERY,
                            left != 0 && (mask & 1) != 0 ? left : -1,
                            right != 0 && (mask & 2) != 0 ? right : -1,
                            caseOnline && caseLevel <= 100 ? caseLevel : -1,
                            caseOnline || caseState == 3 ? caseState : -1);
                case 0xCC:
                    int mode = unsigned(frame[6]);
                    if (unsigned(frame[5]) != MODE_SLOT || mode < 1 || mode > 6) {
                        return null;
                    }
                    int db = mode == 5 && length == 3 ? unsigned(frame[7]) - 6 : UNKNOWN_AMBIENT;
                    return new Report(Query.MODE, mode,
                            db >= -3 && db <= 3 ? db : UNKNOWN_AMBIENT, -1, -1);
                case 0x08:
                    int scene = unsigned(frame[5]);
                    return scene <= 2 ? new Report(Query.SCENE, scene) : null;
                case 0xD5:
                    int quality = unsigned(frame[5]);
                    return quality <= 4 ? new Report(Query.QUALITY, quality) : null;
                case 0xF0:
                    Query touch = touchQuery(unsigned(frame[5]));
                    int function = unsigned(frame[6]);
                    return touch != null && function >= 1 && function <= 9
                            ? new Report(touch, function) : null;
                default:
                    return null;
            }
        }

        private void discard(int count) {
            size -= count;
            System.arraycopy(frame, count, frame, 0, size);
        }
    }
}
