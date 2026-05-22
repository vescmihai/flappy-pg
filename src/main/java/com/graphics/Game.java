package com.graphics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import org.lwjgl.glfw.GLFW;

public class Game {

    static final float TUBERIA_ANCHO  =  0.18f;
    static final float GAP_ALTO       =  0.48f;
    private static final float GAP_MIN_CENTRO = -0.45f;
    private static final float GAP_MAX_CENTRO =  0.45f;

    private static final float VELOCIDAD_BASE    = 0.62f;
    private static final float VELOCIDAD_MAX     = 1.10f;
    private static final float TIEMPO_BASE       = 1.5f;
    private static final float TIEMPO_MIN        = 0.85f;
    private static final int   PUNTOS_POR_NIVEL  = 3;
    private static final int   NIVEL_MAX         = 5;

    private float velocidadActual   = VELOCIDAD_BASE;
    private float tiempoEntreActual = TIEMPO_BASE;
    private int   nivelActual       = 0;

    private final long window;

    final Bird bird1;
    final Bird bird2;
    final Bird bird3;

    int puntajeJ1;
    int puntajeJ2;
    int puntajeJ3;

    // Flags para disparar la gravedad invertida 
    private boolean gravedadActivadaJ1 = false;
    private boolean gravedadActivadaJ2 = false;
    private boolean gravedadActivadaJ3 = false;

    float   timerSpawn;
    boolean started;
    boolean gameOver;

    final List<Tuberia> tuberias = new ArrayList<>();
    private final Random random  = new Random();

    public Game(long window, Bird bird1, Bird bird2, Bird bird3) {
        this.window = window;
        this.bird1  = bird1;
        this.bird2  = bird2;
        this.bird3  = bird3;
    }

    public void reset() {
        bird1.reset();
        bird2.reset();
        bird3.reset();
        timerSpawn           = 0.0f;
        puntajeJ1            = 0;
        puntajeJ2            = 0;
        puntajeJ3            = 0;
        gravedadActivadaJ1   = false;
        gravedadActivadaJ2   = false;
        gravedadActivadaJ3   = false;
        started              = false;
        gameOver             = false;
        tuberias.clear();
        velocidadActual      = VELOCIDAD_BASE;
        tiempoEntreActual    = TIEMPO_BASE;
        nivelActual          = 0;
        actualizarTitulo();
    }

    public void actualizar(float dt) {
        if (!started || gameOver) return;

        bird1.actualizar(dt);
        bird2.actualizar(dt);
        bird3.actualizar(dt);

        // Verificar activacion de gravedad invertida para cada jugador
        verificarGravedadInvertida();

        // El juego termina cuando los 3 jugadores estan muertos
        if (!bird1.vivo && !bird2.vivo && !bird3.vivo) {
            gameOver = true;
            SoundManager.reproducirGameOver();
            actualizarTitulo();
            return;
        }

        // Spawn de tuberias.
        timerSpawn += dt;
        if (timerSpawn >= tiempoEntreActual) {
            timerSpawn = 0.0f;
            spawnTuberia();
        }

        // Mover tuberias, puntaje y colisiones
        Iterator<Tuberia> it = tuberias.iterator();
        while (it.hasNext()) {
            Tuberia t = it.next();
            t.x -= velocidadActual * dt;

            // Puntaje J1
            if (!t.puntuadaJ1 && t.x + (TUBERIA_ANCHO * 0.5f) < bird1.birdX && bird1.vivo) {
                t.puntuadaJ1 = true;
                puntajeJ1++;
                SoundManager.reproducirPunto();
                subirDificultadSiCorresponde();
                actualizarTitulo();
            }
            // Puntaje J2
            if (!t.puntuadaJ2 && t.x + (TUBERIA_ANCHO * 0.5f) < bird2.birdX && bird2.vivo) {
                t.puntuadaJ2 = true;
                puntajeJ2++;
                SoundManager.reproducirPunto();
                subirDificultadSiCorresponde();
                actualizarTitulo();
            }
            // Puntaje J3
            if (!t.puntuadaJ3 && t.x + (TUBERIA_ANCHO * 0.5f) < bird3.birdX && bird3.vivo) {
                t.puntuadaJ3 = true;
                puntajeJ3++;
                SoundManager.reproducirPunto();
                subirDificultadSiCorresponde();
                actualizarTitulo();
            }

            // Colisiones
            if (bird1.vivo && colisionaConTuberia(t, bird1)) bird1.vivo = false;
            if (bird2.vivo && colisionaConTuberia(t, bird2)) bird2.vivo = false;
            if (bird3.vivo && colisionaConTuberia(t, bird3)) bird3.vivo = false;

            if (t.x + (TUBERIA_ANCHO * 0.5f) < -1.3f) {
                it.remove();
            }
        }

        // Comprobar de nuevo si todos murieron en este frame
        if (!bird1.vivo && !bird2.vivo && !bird3.vivo) {
            gameOver = true;
            SoundManager.reproducirGameOver();
            actualizarTitulo();
        }
    }

    private void verificarGravedadInvertida() {
        int umbral = Bird.PUNTOS_GRAVEDAD_INVERTIDA;

        if (!gravedadActivadaJ1 && puntajeJ1 >= umbral && bird1.vivo) {
            bird1.activarGravedadInvertida();
            gravedadActivadaJ1 = true;
        }
        if (!gravedadActivadaJ2 && puntajeJ2 >= umbral && bird2.vivo) {
            bird2.activarGravedadInvertida();
            gravedadActivadaJ2 = true;
        }
        if (!gravedadActivadaJ3 && puntajeJ3 >= umbral && bird3.vivo) {
            bird3.activarGravedadInvertida();
            gravedadActivadaJ3 = true;
        }
    }

    private void subirDificultadSiCorresponde() {
        int mayorPuntaje = Math.max(puntajeJ1, Math.max(puntajeJ2, puntajeJ3));
        int nivelNuevo   = mayorPuntaje / PUNTOS_POR_NIVEL;
        if (nivelNuevo > nivelActual && nivelNuevo <= NIVEL_MAX) {
            nivelActual       = nivelNuevo;
            float t           = (float) nivelActual / (float) NIVEL_MAX;
            velocidadActual   = VELOCIDAD_BASE + (VELOCIDAD_MAX - VELOCIDAD_BASE) * t;
            tiempoEntreActual = TIEMPO_BASE    - (TIEMPO_BASE   - TIEMPO_MIN)     * t;
        }
    }

    private void spawnTuberia() {
        float gapCentro = GAP_MIN_CENTRO + random.nextFloat() * (GAP_MAX_CENTRO - GAP_MIN_CENTRO);
        tuberias.add(new Tuberia(1.2f, gapCentro));
    }

    private boolean colisionaConTuberia(Tuberia t, Bird bird) {
        float birdLeft   = bird.birdX - (Bird.BIRD_ANCHO * 0.5f);
        float birdRight  = bird.birdX + (Bird.BIRD_ANCHO * 0.5f);
        float birdBottom = bird.birdY - (Bird.BIRD_ALTO  * 0.5f);
        float birdTop    = bird.birdY + (Bird.BIRD_ALTO  * 0.5f);

        float pipeLeft  = t.x - (TUBERIA_ANCHO * 0.5f);
        float pipeRight = t.x + (TUBERIA_ANCHO * 0.5f);
        if (birdRight <= pipeLeft || birdLeft >= pipeRight) return false;

        float gapTop    = t.gapCentroY + (GAP_ALTO * 0.5f);
        float gapBottom = t.gapCentroY - (GAP_ALTO * 0.5f);
        return birdTop > gapTop || birdBottom < gapBottom;
    }

    public float getVelocidadActual() { return velocidadActual; }
    public int   getNivelActual()     { return nivelActual; }

    public void actualizarTitulo() {
        String titulo;
        String gi1 = bird1.gravedadInvertida ? "↑" : "";
        String gi2 = bird2.gravedadInvertida ? "↑" : "";
        String gi3 = bird3.gravedadInvertida ? "↑" : "";

        if (!started) {
            titulo = "Flappy Bird 3P | J1[SPACE]:" + puntajeJ1
                   + "  J2[W/↑]:" + puntajeJ2
                   + "  J3[E/→]:" + puntajeJ3
                   + " | Cualquier tecla para empezar";
        } else if (gameOver) {
            titulo = "Flappy Bird 3P | J1:" + puntajeJ1
                   + "  J2:" + puntajeJ2
                   + "  J3:" + puntajeJ3
                   + " | GAME OVER - R para reiniciar";
        } else {
            titulo = "Flappy Bird 3P | J1[SPACE]:" + puntajeJ1 + gi1
                   + "  J2[W/↑]:" + puntajeJ2 + gi2
                   + "  J3[E/→]:" + puntajeJ3 + gi3
                   + " | Nivel:" + nivelActual
                   + " | Gravedad inv. a los " + Bird.PUNTOS_GRAVEDAD_INVERTIDA + " pts";
        }
        GLFW.glfwSetWindowTitle(window, titulo);
    }
}
