package dev.skyliners.fixtures;

import dev.blockpilot.fixture.FakeApi;
import dev.skyliners.compat.blockpilot.FixtureCommands;

public final class BlockpilotOutsideItsCommands {
    private BlockpilotOutsideItsCommands() {
    }

    public static String named(FakeApi api, FixtureCommands commands) {
        return String.valueOf(api) + commands;
    }
}
