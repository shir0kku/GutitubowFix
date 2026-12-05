package com.azerl0.gutitubow.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EntityFlagManager {
    private final JavaPlugin plugin;
    // クライアント側へ追加付与している差分フラグ（例: 0x40 発光）のみを保持する
    private final Map<UUID, Map<UUID, Byte>> clientSideFlags = new HashMap<>();
    private final BukkitTask resendTask;

    public EntityFlagManager(JavaPlugin plugin) {
        this.plugin = plugin;

        resendTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    resendFlags(onlinePlayer);
                }
            }
        }.runTaskTimer(plugin, 15L, 1L);
    }

    public void addFlag(Player viewer, Entity target, byte flag) {
        Map<UUID, Byte> map = clientSideFlags.computeIfAbsent(
                viewer.getUniqueId(),
                k -> new HashMap<>()
        );

        UUID entityUUID = target.getUniqueId();
        byte currentExtra = map.getOrDefault(entityUUID, (byte) 0);
        byte newExtra = (byte) (currentExtra | flag);

        map.put(entityUUID, newExtra);
        sendFlagPacket(viewer, target, (byte) (getCurrentFlag(target) | newExtra));
    }

    public void removeFlag(Player viewer, Entity target, byte flag) {
        Map<UUID, Byte> map = clientSideFlags.get(viewer.getUniqueId());
        UUID entityUUID = target.getUniqueId();
        byte newExtra = 0;

        if (map != null) {
            byte currentExtra = map.getOrDefault(entityUUID, (byte) 0);
            newExtra = (byte) (currentExtra & ~flag);
            if (newExtra == 0) {
                map.remove(entityUUID);
                if (map.isEmpty()) {
                    clientSideFlags.remove(viewer.getUniqueId());
                }
            } else {
                map.put(entityUUID, newExtra);
            }
        }
        sendFlagPacket(viewer, target, (byte) (getCurrentFlag(target) | newExtra));
    }

    public boolean hasFlag(Player viewer, Entity target, byte flag) {
        Map<UUID, Byte> map = clientSideFlags.get(viewer.getUniqueId());
        byte extra = (map != null) ? map.getOrDefault(target.getUniqueId(), (byte) 0) : (byte) 0;
        byte combined = (byte) (getCurrentFlag(target) | extra);
        return (combined & flag) != 0;
    }

    public byte getFlag(Player viewer, UUID targetUUID) {
        Map<UUID, Byte> map = clientSideFlags.get(viewer.getUniqueId());
        byte base = 0;

        Entity entity = Bukkit.getEntity(targetUUID);
        if (entity != null) {
            base = getCurrentFlag(entity);
        }
        byte extra = (map != null) ? map.getOrDefault(targetUUID, (byte) 0) : (byte) 0;
        return (byte) (base | extra);
    }

    public @NotNull Byte getFlag(Player viewer, Entity target) {
        Map<UUID, Byte> map = clientSideFlags.get(viewer.getUniqueId());
        byte extra = (map != null) ? map.getOrDefault(target.getUniqueId(), (byte) 0) : (byte) 0;
        return (byte) (getCurrentFlag(target) | extra);
    }

    public void removeViewer(Player viewer) {
        clientSideFlags.remove(viewer.getUniqueId());
    }

    public void removeEntity(Entity entity) {
        UUID entityUUID = entity.getUniqueId();
        for (Map<UUID, Byte> map : clientSideFlags.values()) {
            map.remove(entityUUID);
        }
    }

    public void clearAll() {
        clientSideFlags.clear();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (viewer.getUniqueId().equals(target.getUniqueId())) continue;
                sendFlagPacket(viewer, target, getCurrentFlag(target));
            }
        }
    }

    public void resendFlags(Player viewer) {
        Map<UUID, Byte> map = clientSideFlags.get(viewer.getUniqueId());
        if (map == null || map.isEmpty()) return;

        for (Map.Entry<UUID, Byte> entry : map.entrySet()) {
            UUID entityUUID = entry.getKey();
            byte extraFlags = entry.getValue();

            Entity target = findEntityByUUID(viewer, entityUUID);
            if (target != null) {
                sendFlagPacket(viewer, target, (byte) (getCurrentFlag(target) | extraFlags));
            }
        }
    }

    public void resendFlag(Player viewer, UUID target) {
        Entity targetEntity = Bukkit.getEntity(target);
        if (targetEntity == null) return;
        sendFlagPacket(viewer, targetEntity, getFlag(viewer, target));
    }

    public void resendFlag(Player viewer, Entity target) {
        sendFlagPacket(viewer, target, getFlag(viewer, target));
    }

    @Nullable
    private Entity findEntityByUUID(Player viewer, UUID entityUUID) {
        return viewer.getWorld().getEntity(entityUUID);
    }

    @Nullable
    public Entity findEntityById(Player viewer, int entityId) {
        for (Entity entity : viewer.getWorld().getEntities()) {
            if (entity.getEntityId() == entityId) return entity;
        }
        return null;
    }

    public void sendFlagPacket(Player viewer, Entity target, byte flags) {
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(
                target.getEntityId(),
                List.of(new EntityData<>(0, EntityDataTypes.BYTE, flags))
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }

    public byte getCurrentFlag(Entity entity) {
        byte flags = (byte) 0;
        if (entity.isSneaking()) flags = (byte) (flags | 0x02);

        if (entity instanceof Player player && player.isSprinting()) flags = (byte) (flags | 0x08);

        if (entity instanceof LivingEntity livingEntity && livingEntity.isSwimming()) flags = (byte) (flags | 0x10);

        // 修正: 0x32 -> 0x20 (Invisible bit = 32 decimal)
        if (entity instanceof LivingEntity livingEntity && livingEntity.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            flags = (byte) (flags | 0x20);
        }

        if (entity.isGlowing()) flags = (byte) (flags | 0x40);

        // 修正: 0x128 (0x28 = Invisible+Sprinting に切り捨てられていた) -> 0x80 (Elytra gliding bit = 128 decimal)
        if (entity instanceof LivingEntity livingEntity && livingEntity.isGliding()) {
            flags = (byte) (flags | 0x80);
        }

        return flags;
    }
}
