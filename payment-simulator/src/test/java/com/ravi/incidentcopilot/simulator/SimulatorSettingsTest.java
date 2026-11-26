package com.ravi.incidentcopilot.simulator;

import com.ravi.incidentcopilot.contracts.SimulatorContract;
import com.ravi.incidentcopilot.contracts.SimulatorContract.Action;
import com.ravi.incidentcopilot.contracts.SimulatorContract.Operation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SimulatorSettingsTest {
    @Test
    void operationHashBindsIdentityActionAndRevision() {
        UUID id = UUID.fromString("56a19800-0873-4e12-a634-37c6e6decb61");
        String hash = SimulatorContract.operationHash(new Operation(id, Action.RESTORE_DB_POOL, 5, null));
        assertThat(hash).matches("[0-9a-f]{64}");
        assertThat(SimulatorContract.operationHash(new Operation(id, Action.RESTORE_DB_POOL, 5, hash)))
                .isEqualTo(hash);
        assertThat(SimulatorContract.operationHash(new Operation(id, Action.RESTORE_DB_POOL, 6, hash)))
                .isNotEqualTo(hash);
        assertThat(SimulatorContract.operationHash(new Operation(id, Action.RESTORE_GATEWAY, 5, hash)))
                .isNotEqualTo(hash);
    }
}
