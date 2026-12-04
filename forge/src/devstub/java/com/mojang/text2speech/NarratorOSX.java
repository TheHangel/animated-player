package com.mojang.text2speech;

/**
 * Dev runs on macOS arm64 only (never in the jar): the narrator of 1.12 loads a native bridge that exists for
 * x86_64 only, which stops the game from starting. This silent narrator comes first on the dev classpath.
 */
public class NarratorOSX implements Narrator {
    @Override
    public void say(String msg) {
    }

    @Override
    public void clear() {
    }

    @Override
    public boolean active() {
        return false;
    }
}
