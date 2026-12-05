package io.github.b0nlock.bestspectator.session;

import java.util.Arrays;

public final class BoatPassengerIds {
    private BoatPassengerIds() {
    }

    public static int[] replaceDriver(int[] passengerIds, int targetId, int placeholderId) {
        int remainingPassengers = 0;
        boolean placeholderPresent = false;
        for (int passengerId : passengerIds) {
            if (passengerId == placeholderId) {
                placeholderPresent = true;
            } else if (passengerId != targetId) {
                remainingPassengers++;
            }
        }

        int[] updated = new int[remainingPassengers + 1];
        updated[0] = placeholderId;
        int index = 1;
        for (int passengerId : passengerIds) {
            if (passengerId != targetId && passengerId != placeholderId) {
                updated[index++] = passengerId;
            }
        }
        return placeholderPresent && Arrays.equals(passengerIds, updated)
                ? passengerIds
                : updated;
    }
}
