package com.example;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class PvPAnalyzerClient implements ClientModInitializer {

    private int totalClicks = 0;
    private int successfulHits = 0;
    private int currentCombo = 0;
    private int maxCombo = 0;
    private int wTapCount = 0;

    private boolean wasAttackPressed = false;
    private boolean lastSprintState = false;
    private long lastCombatTime = 0;
    private boolean inCombat = false;

    private final List<Long> clickTimestamps = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;

            long now = System.currentTimeMillis();

            // Отслеживание кликов
            boolean isAttackPressed = client.options.attackKey.isPressed();
            if (isAttackPressed && !wasAttackPressed) {
                clickTimestamps.add(now);
                totalClicks++;
            }
            wasAttackPressed = isAttackPressed;

            // Отслеживание ударов по сущности
            if (client.crosshairTarget != null && client.crosshairTarget.getType() == net.minecraft.util.hit.HitResult.Type.ENTITY) {
                if (isAttackPressed) {
                    successfulHits++;
                    lastCombatTime = now;
                    inCombat = true;

                    if (!client.player.isSprinting() && lastSprintState) {
                        wTapCount++;
                    }
                }
            }

            // Фиксация получения урона
            if (client.player.hurtTime > 0) {
                if (currentCombo > maxCombo) maxCombo = currentCombo;
                currentCombo = 0;
            }

            lastSprintState = client.player.isSprinting();

            // Завершение сессии после 5 сек бездействия
            if (inCombat && (now - lastCombatTime > 5000)) {
                inCombat = false;

                double durationSeconds = (clickTimestamps.isEmpty()) ? 1 : 
                    (clickTimestamps.get(clickTimestamps.size() - 1) - clickTimestamps.get(0)) / 1000.0;
                
                if (durationSeconds <= 0) durationSeconds = 1;
                
                double avgCps = totalClicks / durationSeconds;
                double accuracy = totalClicks > 0 ? ((double) successfulHits / totalClicks) * 100 : 0;

                File file = new File(client.runDirectory, "pvp_stats.txt");
                try (PrintWriter writer = new PrintWriter(new FileWriter(file, true))) {
                    DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
                    writer.println("=== PvP Сессия [" + dtf.format(LocalDateTime.now()) + "] ===");
                    writer.printf("Средний CPS: %.2f\n", avgCps);
                    writer.printf("Всего кликов: %d | Попаданий: %d\n", totalClicks, successfulHits);
                    writer.printf("Точность (Accuracy): %.1f%%\n", accuracy);
                    writer.printf("Макс. комбо: %d\n", maxCombo);
                    writer.printf("Успешных W-Tap/S-Tap: %d\n", wTapCount);
                    writer.println("-----------------------------------------------\n");
                } catch (IOException e) {
                    e.printStackTrace();
                }

                totalClicks = 0;
                successfulHits = 0;
                currentCombo = 0;
                maxCombo = 0;
                wTapCount = 0;
                clickTimestamps.clear();
            }
        });
    }
}
