package com.graphics;

/**
 * Modelo de una tuberia.
 * Tiene tres flags de puntaje: uno por jugador (J1 J2 J3)
 */
public class Tuberia {
    float x;
    float gapCentroY;
    boolean puntuadaJ1;
    boolean puntuadaJ2;
    boolean puntuadaJ3;

    Tuberia(float x, float gapCentroY) {
        this.x = x;
        this.gapCentroY = gapCentroY;
    }
}
