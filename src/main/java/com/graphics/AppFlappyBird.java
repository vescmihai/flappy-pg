package com.graphics;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

public class AppFlappyBird {

    private static final int ANCHO = 900;
    private static final int ALTO  = 700;

    private long         window;
    private Bird         bird1;   // Jugador 1 - SPACE
    private Bird         bird2;   // Jugador 2 - W / flecha ARRIBA
    private Bird         bird3;   // Jugador 3 - E / flecha DERECHA
    private Game         game;
    private Renderer     renderer;
    private InputManager input;

    public void run() {
        init();
        game.reset();
        loop();
        cleanup();
    }

    private void init() {
        if (!GLFW.glfwInit()) {
            throw new IllegalStateException("No se pudo iniciar GLFW");
        }

        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,               GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE,             GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,        GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);

        window = GLFW.glfwCreateWindow(ANCHO, ALTO, "Flappy Bird 3P", 0, 0);
        if (window == 0) {
            throw new RuntimeException("No se pudo crear la ventana");
        }

        GLFW.glfwMakeContextCurrent(window);
        GLFW.glfwSwapInterval(1);
        GLFW.glfwShowWindow(window);

        renderer = new Renderer();
        renderer.init();

        SoundManager.init();

        bird1 = new Bird(Bird.BIRD_X_J1);
        bird2 = new Bird(Bird.BIRD_X_J2);
        bird3 = new Bird(Bird.BIRD_X_J3);
        game  = new Game(window, bird1, bird2, bird3);
        input = new InputManager(window);
    }

    private void procesarInput() {
        if (input.escPresionado()) {
            GLFW.glfwSetWindowShouldClose(window, true);
        }

        if (input.spacePresionado()) {
            if (game.gameOver) game.reset();
            game.started = true;
            bird1.saltar();
        }

        if (input.wPresionado()) {
            if (game.gameOver) game.reset();
            game.started = true;
            bird2.saltar();
        }

        if (input.ePresionado()) {
            if (game.gameOver) game.reset();
            game.started = true;
            bird3.saltar();
        }

        if (input.rPresionado() && game.gameOver) {
            game.reset();
        }
    }

    private void loop() {
        float ultimoTiempo = (float) GLFW.glfwGetTime();
        while (!GLFW.glfwWindowShouldClose(window)) {
            float ahora = (float) GLFW.glfwGetTime();
            float dt    = ahora - ultimoTiempo;
            ultimoTiempo = ahora;
            if (dt > 0.033f) dt = 0.033f;

            procesarInput();
            game.actualizar(dt);
            renderer.render(bird1, bird2, bird3, game.tuberias,
                            game.started, game.gameOver,
                            game.puntajeJ1, game.puntajeJ2, game.puntajeJ3,
                            game.getVelocidadActual(), game.getNivelActual());

            GLFW.glfwSwapBuffers(window);
            GLFW.glfwPollEvents();
        }
    }

    private void cleanup() {
        renderer.cleanup();
        SoundManager.cleanup();
        GLFW.glfwDestroyWindow(window);
        GLFW.glfwTerminate();
    }

    public static void main(String[] args) {
        new AppFlappyBird().run();
    }
}
