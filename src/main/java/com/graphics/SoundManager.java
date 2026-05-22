package com.graphics;

import javax.sound.sampled.*;
import java.io.File;
import java.io.IOException;

/**
 * SoundManager:
 * Carga y reproduce archivos WAV de forma simple sin bloquear el juego.
 */
public class SoundManager {

    private static Clip clipSalto;
    private static Clip clipPunto;
    private static Clip clipGameOver;

    /**
     * Inicializa el SoundManager.
     * Carga los 3 archivos WAV desde la carpeta resources/sounds/.
     */
    public static void init() {
        try {
            // Cargar clip de salto
            clipSalto = cargarWAV("src/main/resources/sounds/salto.wav");
            
            // Cargar clip de punto
            clipPunto = cargarWAV("src/main/resources/sounds/punto.wav");
            
            // Cargar clip de game over
            clipGameOver = cargarWAV("src/main/resources/sounds/gameover.wav");
            
            System.out.println("[SoundManager] Sonidos cargados correctamente");
        } catch (Exception e) {
            System.err.println("[SoundManager] Error cargando sonidos: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Carga un archivo WAV y devuelve un Clip listo para reproducir.
     */
    private static Clip cargarWAV(String rutaArchivo) throws IOException, UnsupportedAudioFileException, LineUnavailableException {
        File file = new File(rutaArchivo);
        
        if (!file.exists()) {
            System.err.println("[SoundManager] Archivo no encontrado: " + rutaArchivo);
            return null;
        }

        AudioInputStream audioStream = AudioSystem.getAudioInputStream(file);
        Clip clip = AudioSystem.getClip();
        clip.open(audioStream);
        return clip;
    }

    /**
     * Reproduce el sonido de salto.
     * Si ya se está reproduciendo, lo reinicia desde el inicio.
     */
    public static void reproducirSalto() {
        reproducir(clipSalto, "salto");
    }

    /**
     * Reproduce el sonido de punto anotado.
     */
    public static void reproducirPunto() {
        reproducir(clipPunto, "punto");
    }

    /**
     * Reproduce el sonido de game over.
     */
    public static void reproducirGameOver() {
        reproducir(clipGameOver, "game over");
    }

    /**
     * Utilidad: reproduce un clip deteniéndolo primero si ya está en marcha.
     */
    private static void reproducir(Clip clip, String nombre) {
        if (clip == null) {
            System.err.println("[SoundManager] Clip nulo para: " + nombre);
            return;
        }

        try {
            // Si ya se está reproduciendo, reinicia desde el inicio
            if (clip.isRunning()) {
                clip.stop();
            }
            clip.setFramePosition(0);
            clip.start();
        } catch (Exception e) {
            System.err.println("[SoundManager] Error reproduciendo " + nombre + ": " + e.getMessage());
        }
    }

    /**
     * Limpia recursos
     */
    public static void cleanup() {
        if (clipSalto != null) clipSalto.close();
        if (clipPunto != null) clipPunto.close();
        if (clipGameOver != null) clipGameOver.close();
        System.out.println("[SoundManager] Recursos liberados");
    }
}