package com.graphics;

import org.lwjgl.glfw.GLFW;


public class InputManager {

    private final long window;

    private boolean prevSpace;   // J1
    private boolean prevW;       // J2
    private boolean prevArriba;  // J2 alternativa
    private boolean prevE;       // J3
    private boolean prevDerecha; // J3 alternativa
    private boolean prevR;

    public InputManager(long window) {
        this.window = window;
    }

    public void reset() {
        prevSpace   = false;
        prevW       = false;
        prevArriba  = false;
        prevE       = false;
        prevDerecha = false;
        prevR       = false;
    }

    /** ESC para salir */
    public boolean escPresionado() {
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
    }

    /** SPACE - salto del Jugador 1 */
    public boolean spacePresionado() {
        boolean ahora  = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS;
        boolean flanco = ahora && !prevSpace;
        prevSpace = ahora;
        return flanco;
    }

    /** W o flecha ARRIBA - salto del Jugador 2 */
    public boolean wPresionado() {
        boolean ahoraW      = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_W)  == GLFW.GLFW_PRESS;
        boolean ahoraArriba = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_UP) == GLFW.GLFW_PRESS;
        boolean ahora  = ahoraW || ahoraArriba;
        boolean flanco = ahora && !(prevW || prevArriba);
        prevW      = ahoraW;
        prevArriba = ahoraArriba;
        return flanco;
    }

    /** E o flecha DERECHA jugador 3 */
    public boolean ePresionado() {
        boolean ahoraE      = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_E)     == GLFW.GLFW_PRESS;
        boolean ahoraDer    = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT)  == GLFW.GLFW_PRESS;
        boolean ahora  = ahoraE || ahoraDer;
        boolean flanco = ahora && !(prevE || prevDerecha);
        prevE       = ahoraE;
        prevDerecha = ahoraDer;
        return flanco;
    }

    /** R para reiniciar en game over */
    public boolean rPresionado() {
        boolean ahora  = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_R) == GLFW.GLFW_PRESS;
        boolean flanco = ahora && !prevR;
        prevR = ahora;
        return flanco;
    }
}
