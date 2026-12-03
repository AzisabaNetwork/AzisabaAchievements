package net.azisaba.azisabaachievements.spigot.network;

import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketSender;
import net.azisaba.azisabaachievements.api.util.Either;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Matches proxy responses to requests by their sequence id.
 */
public final class ProxyRequests {
    private static final long TIMEOUT_SECONDS = 10;

    private final Map<UUID, CompletableFuture<Object>> pending = new ConcurrentHashMap<>();
    private final PacketSender packetSender;

    public ProxyRequests(@NotNull PacketSender packetSender) {
        this.packetSender = packetSender;
    }

    /**
     * Sends a request. The future completes when {@link #complete(UUID, Either)} is called with the same sequence id,
     * and completes exceptionally if the proxy returns an error or does not respond in time.
     * @param seq the sequence id of the packet
     * @param packet the packet
     * @return the future
     */
    @SuppressWarnings("unchecked")
    public <T> @NotNull CompletableFuture<T> send(@NotNull UUID seq, @NotNull Packet<?> packet) {
        CompletableFuture<Object> future = new CompletableFuture<>();
        pending.put(seq, future);
        future.whenComplete((result, throwable) -> pending.remove(seq));
        packetSender.sendPacket(packet);
        return (CompletableFuture<T>) future.orTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Sends a request and blocks until the response arrives. Must not be called from the main thread.
     * @param seq the sequence id of the packet
     * @param packet the packet
     * @return the result
     * @throws IllegalStateException if the proxy returns an error or does not respond in time
     */
    public <T> T sendAndWait(@NotNull UUID seq, @NotNull Packet<?> packet) {
        try {
            return this.<T>send(seq, packet).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the proxy", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof TimeoutException) {
                throw new IllegalStateException("Timed out waiting for the proxy", cause);
            }
            throw new IllegalStateException(cause.getMessage(), cause);
        }
    }

    public void complete(@NotNull UUID seq, @NotNull Either<String, ?> result) {
        CompletableFuture<Object> future = pending.remove(seq);
        if (future == null) {
            return;
        }
        if (result.isLeft()) {
            future.completeExceptionally(new IllegalStateException(result.getLeft()));
        } else {
            future.complete(result.getRight());
        }
    }
}
