package com.graphics;

public class Bird {

    static final float BIRD_ANCHO = 0.10f;
    static final float BIRD_ALTO  = 0.10f;

    private static final float GRAVEDAD            = -1.9f;
    private static final float IMPULSO_SALTO       =  0.85f;
    private static final float VELOCIDAD_MAX_CAIDA = -1.8f;

    static final float BIRD_X_J1 = -0.55f;
    static final float BIRD_X_J2 = -0.35f;
    static final float BIRD_X_J3 = -0.15f;

    /** Puntos necesarios para activar la gravedad invertida. */
    static final int   PUNTOS_GRAVEDAD_INVERTIDA = 3;

    /** Segundos que dura el efecto de gravedad invertida. */
    static final float DURACION_INVERSION = 5.0f;

    final float birdX;

    float   birdY;
    float   birdVelY;
    boolean vivo;

    // Acumulador de tiempo para la animacion del ala.
    float tiempoAla = 0.0f;

    // --- GRAVEDAD INVERTIDA ---
    boolean gravedadInvertida = false;
    float   tiempoInversion   = 0.0f;

    public Bird(float birdX) {
        this.birdX = birdX;
    }

    public void reset() {
        birdY             = 0.0f;
        birdVelY          = 0.0f;
        vivo              = true;
        tiempoAla         = 0.0f;
        gravedadInvertida = false;
        tiempoInversion   = 0.0f;
    }

    /** Activa el efecto de gravedad invertida (o reinicia su duracion). */
    public void activarGravedadInvertida() {
        gravedadInvertida = true;
        tiempoInversion   = DURACION_INVERSION;
        birdVelY = IMPULSO_SALTO; // impulso inicial hacia arriba
    }

    public void saltar() {
        if (!vivo) return;
        birdVelY = gravedadInvertida ? -IMPULSO_SALTO : IMPULSO_SALTO;
        SoundManager.reproducirSalto();
    }

    public void actualizar(float dt) {
        if (!vivo) return;

        // Temporizador de gravedad invertida.
        if (gravedadInvertida) {
            tiempoInversion -= dt;
            if (tiempoInversion <= 0.0f) {
                gravedadInvertida = false;
                tiempoInversion   = 0.0f;
                if (birdVelY > 0.0f) birdVelY = 0.0f; // suavizar retorno
            }
        }

        // Gravedad: normal (hacia abajo) o invertida (hacia arriba).
        float gravedad = gravedadInvertida ? -GRAVEDAD : GRAVEDAD;
        birdVelY += gravedad * dt;

        // Limitar velocidad maxima en ambas direcciones.
        if (!gravedadInvertida && birdVelY < VELOCIDAD_MAX_CAIDA) {
            birdVelY = VELOCIDAD_MAX_CAIDA;
        }
        if (gravedadInvertida && birdVelY > -VELOCIDAD_MAX_CAIDA) {
            birdVelY = -VELOCIDAD_MAX_CAIDA;
        }

        birdY += birdVelY * dt;

        // Animacion del ala.
        tiempoAla += dt;
        if (tiempoAla > 6.2832f) tiempoAla -= 6.2832f;

        // Colision con bordes -> muere.
        float birdTop    = birdY + (BIRD_ALTO * 0.5f);
        float birdBottom = birdY - (BIRD_ALTO * 0.5f);
        if (birdTop >= 1.0f || birdBottom <= -1.0f) {
            vivo = false;
        }
    }
}
