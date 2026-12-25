package dev.hyperion.client;

/** Repeat the same cases with 8x longer batches after 12 warm-up rounds. */
public final class NovaSustained extends NovaTextPerf {
    @Override public void onInitializeClient(){
        sustained=true;
        super.onInitializeClient();
    }
}
