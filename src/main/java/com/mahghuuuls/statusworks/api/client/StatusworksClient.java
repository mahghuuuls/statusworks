package com.mahghuuuls.statusworks.api.client;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/** Where an addon finds the {@link StatusworksClientView} and registers its {@link PotionDetailProvider}s. */
public final class StatusworksClient {

    private static volatile StatusworksClientView view;
    private static final List<PotionDetailProvider> POTION_DETAIL_PROVIDERS = new CopyOnWriteArrayList<>();

    private StatusworksClient() {
    }

    /** The client view, or null on a dedicated server and before the client has started. */
    @Nullable
    public static StatusworksClientView view() {
        return view;
    }

    /**
     * Installed once by Statusworks on the physical client; addons do not call it.
     *
     * @throws IllegalStateException when a view is already installed
     */
    public static synchronized void install(StatusworksClientView clientView) {
        if (view != null) {
            throw new IllegalStateException("the Statusworks client view is installed by Statusworks only");
        }
        view = clientView;
    }

    /**
     * Adds a provider of detail lines for the Statusworks HUD tooltip of the player's own potion effects. Register it
     * during mod loading. It works before or after Statusworks has started its client side; on a dedicated server the
     * provider is kept and never called, so registering from common code is safe. Providers run in registration
     * order. The same provider registered twice runs twice, and its failures count once per run.
     *
     * @throws NullPointerException when {@code provider} is null
     * @since 1.5.0
     */
    public static void registerPotionDetailProvider(PotionDetailProvider provider) {
        POTION_DETAIL_PROVIDERS.add(Objects.requireNonNull(provider, "provider"));
    }

    /**
     * The registered providers in registration order, read-only. Statusworks' own client code reads it to build the
     * tooltip; addons do not need it.
     *
     * @since 1.5.0
     */
    public static List<PotionDetailProvider> potionDetailProviders() {
        return Collections.unmodifiableList(POTION_DETAIL_PROVIDERS);
    }
}
