package com.graphics;

import java.nio.FloatBuffer;
import java.util.List;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;


public class Renderer {

    private static final float TUBERIA_ANCHO     = 0.18f;
    private static final float GAP_ALTO          = 0.48f;

    // La tapa de la tuberia es mas ancha que el cuerpo 
    private static final float TUBERIA_CAP_ANCHO = 0.22f;
    private static final float TUBERIA_CAP_ALTO  = 0.06f;

    // Segmentos del triangle fan para ojos y nubes
    private static final int   SEGMENTOS_OJO    = 10;
    private static final int   SEGMENTOS_NUBE   = 18;

    // Duracion de cada estado del parpadeo en segundos
    private static final float PERIODO_PARPADEO = 0.12f;

    // -------------------------------------------------------------------------
    // Recursos OpenGL
    // -------------------------------------------------------------------------

    // Shader principal: color uniforme + transformacion (offset, scale, angle).
    private int programa;

    // Shader de gradiente: color interpolado por vertice, sin transformacion.
    private int programaGradiente;

    // VAO/VBO estatico: quad unitario [-0.5, 0.5] reutilizado para cuerpos y suelo.
    private int vaoQuad;
    private int vboQuad;

    // VAO/VBO dinamico: formas arbitrarias que se reescriben cada frame
    private int vaoDin;
    private int vboDin;

    // VAO/VBO del quad de fondo: cubre toda la pantalla con colores por vertice
    private int vaoFondo;
    private int vboFondo;

    // Locations de los uniforms del shader principal.
    private int uOffset;
    private int uScale;
    private int uColor;
    private int uAngle;

    // Acumulador de tiempo para el efecto de parpadeo de los jugadores muertos
    private float tiempoParpadeo = 0.0f;

    // Posiciones fijas de las nubes: { centroX, centroY, radioX, radioY }
    // Las nubes son estaticas (no se mueven) para mantener el ejemplo simple.
    private static final float[][] NUBES = {
        { -0.70f, 0.72f, 0.25f, 0.10f },
        { -0.10f, 0.82f, 0.30f, 0.11f },
        {  0.45f, 0.67f, 0.22f, 0.09f },
        {  0.80f, 0.76f, 0.28f, 0.10f },
        { -0.40f, 0.57f, 0.18f, 0.08f },
    };

    // =========================================================================
    // INICIALIZACION
    // =========================================================================

    public void init() {
        GL.createCapabilities();
        crearShaderPrincipal();
        crearShaderGradiente();
        crearQuadBase();
        crearVaoDinamico();
        crearVaoFondo();
    }

    // -------------------------------------------------------------------------
    // El orden escala->rotacion->traslacion es critico para que el pajaro
    // gire sobre su propio centro y no sobre el origen de pantalla.
    // -------------------------------------------------------------------------

    private void crearShaderPrincipal() {
        String vertexSrc = """
            #version 330 core
            layout (location = 0) in vec3 aPos;
            uniform vec2  uOffset;
            uniform vec2  uScale;
            uniform float uAngle;
            void main() {
                // 1. Escalar en coordenadas locales.
                vec2 scaled = aPos.xy * uScale;
                // 2. Rotar 2D: x' = x*cos - y*sin  /  y' = x*sin + y*cos
                float c = cos(uAngle);
                float s = sin(uAngle);
                vec2 rotated = vec2(scaled.x * c - scaled.y * s,
                                    scaled.x * s + scaled.y * c);
                // 3. Trasladar al centro del objeto en pantalla.
                gl_Position = vec4(rotated + uOffset, aPos.z, 1.0);
            }
            """;

        String fragmentSrc = """
            #version 330 core
            uniform vec3 uColor;
            out vec4 fragColor;
            void main() {
                fragColor = vec4(uColor, 1.0);
            }
            """;

        programa = enlazarPrograma(
            compilar(vertexSrc,   GL20.GL_VERTEX_SHADER),
            compilar(fragmentSrc, GL20.GL_FRAGMENT_SHADER)
        );

        // Obtener las locations de los uniforms una sola vez (mas eficiente
        // que llamar a glGetUniformLocation en cada frame).
        uOffset = GL20.glGetUniformLocation(programa, "uOffset");
        uScale  = GL20.glGetUniformLocation(programa, "uScale");
        uColor  = GL20.glGetUniformLocation(programa, "uColor");
        uAngle  = GL20.glGetUniformLocation(programa, "uAngle");

        if (uOffset == -1 || uScale == -1 || uColor == -1 || uAngle == -1) {
            throw new RuntimeException("No se pudieron obtener uniforms del shader principal");
        }
    }



    private void crearShaderGradiente() {
        String vertexSrc = """
            #version 330 core
            layout (location = 0) in vec3 aPos;
            layout (location = 1) in vec3 aColor;
            out vec3 vColor;
            void main() {
                gl_Position = vec4(aPos, 1.0);
                // Pasar el color al fragment shader; OpenGL lo interpolara
                // automaticamente segun la posicion del fragmento en el triangulo.
                vColor = aColor;
            }
            """;

        String fragmentSrc = """
            #version 330 core
            in  vec3 vColor;
            out vec4 fragColor;
            void main() {
                fragColor = vec4(vColor, 1.0);
            }
            """;

        programaGradiente = enlazarPrograma(
            compilar(vertexSrc,   GL20.GL_VERTEX_SHADER),
            compilar(fragmentSrc, GL20.GL_FRAGMENT_SHADER)
        );
    }

    // -------------------------------------------------------------------------
    // Helpers de compilacion de shaders
    // -------------------------------------------------------------------------

    /**
     * Compila un shader GLSL y lanza una excepcion si hay errores.
     * @param src  codigo fuente GLSL
     * @param tipo GL_VERTEX_SHADER o GL_FRAGMENT_SHADER
     */
    private int compilar(String src, int tipo) {
        int shader = GL20.glCreateShader(tipo);
        GL20.glShaderSource(shader, src);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new RuntimeException("Error al compilar shader: "
                    + GL20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    /**
     * Enlaza un vertex y un fragment shader en un programa, los elimina
     * una vez enlazados (ya no son necesarios por separado) y devuelve
     * el ID del programa listo para usar.
     */
    private int enlazarPrograma(int vs, int fs) {
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, vs);
        GL20.glAttachShader(p, fs);
        GL20.glLinkProgram(p);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new RuntimeException("Error al enlazar programa: "
                    + GL20.glGetProgramInfoLog(p));
        }
        // Los shaders compilados ya no se necesitan despues del link.
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return p;
    }



    private void crearVaoFondo() {
        float[] v = {
            // posX   posY   posZ    r      g      b
            -1.0f,  1.0f,  0.0f,   0.20f, 0.48f, 0.82f,  // arriba-izq (azul)
             1.0f,  1.0f,  0.0f,   0.20f, 0.48f, 0.82f,  // arriba-der (azul)
             1.0f, -1.0f,  0.0f,   0.62f, 0.88f, 0.98f,  // abajo-der  (celeste)
            -1.0f,  1.0f,  0.0f,   0.20f, 0.48f, 0.82f,  // arriba-izq (azul)
             1.0f, -1.0f,  0.0f,   0.62f, 0.88f, 0.98f,  // abajo-der  (celeste)
            -1.0f, -1.0f,  0.0f,   0.62f, 0.88f, 0.98f,  // abajo-izq  (celeste)
        };

        vaoFondo = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vaoFondo);

        vboFondo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboFondo);
        FloatBuffer buf = BufferUtils.createFloatBuffer(v.length);
        buf.put(v).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_STATIC_DRAW);

        int stride = 6 * Float.BYTES;

        // Atributo 0: posicion (xyz) - offset 0.
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L);
        GL20.glEnableVertexAttribArray(0);

        // Atributo 1: color (rgb) - offset 3 floats desde el inicio del vertice.
        GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, stride, 3L * Float.BYTES);
        GL20.glEnableVertexAttribArray(1);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    // -------------------------------------------------------------------------
    // VAO ESTATICO: quad unitario [-0.5, 0.5]
    // Se usa para cualquier rectangulo (tuberias, cuerpo del pajaro, suelo).
    // El shader lo escala con uScale y lo posiciona con uOffset.
    // -------------------------------------------------------------------------

    private void crearQuadBase() {
        float[] v = {
            -0.5f, -0.5f, 0f,
             0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f, -0.5f, 0f,
             0.5f,  0.5f, 0f,
            -0.5f,  0.5f, 0f
        };

        vaoQuad = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vaoQuad);

        vboQuad = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboQuad);
        FloatBuffer buf = BufferUtils.createFloatBuffer(v.length);
        buf.put(v).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_STATIC_DRAW);

        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 3 * Float.BYTES, 0);
        GL20.glEnableVertexAttribArray(0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    // -------------------------------------------------------------------------
    // VAO DINAMICO: formas arbitrarias 
    //
    // GL_DYNAMIC_DRAW indica que el contenido del buffer cambia frecuentemente
    // Se reserva espacio para hasta 85 vertices (85 * 3 floats = 255 floats),
    // glBufferSubData reescribe el contenido sin reasignar memoria en la GPU.
    // -------------------------------------------------------------------------

    private void crearVaoDinamico() {
        vaoDin = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vaoDin);

        vboDin = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboDin);
        // Reservar 256 floats = 85 vertices * 3 floats/vertice (aprox).
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 256 * Float.BYTES, GL15.GL_DYNAMIC_DRAW);

        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 3 * Float.BYTES, 0);
        GL20.glEnableVertexAttribArray(0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    /**
     * Sube vertices al VBO dinamico y los dibuja con el primitivo indicado.
     * glBufferSubData reemplaza el contenido sin reasignar memoria en la GPU.
     */

    private void dibujarForma(float[] vertices, int primitivo) {
        GL30.glBindVertexArray(vaoDin);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboDin);
        FloatBuffer buf = BufferUtils.createFloatBuffer(vertices.length);
        buf.put(vertices).flip();
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, buf);
        GL11.glDrawArrays(primitivo, 0, vertices.length / 3);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }


    // =========================================================================
    // TEXTO BITMAP
    // =========================================================================

    /**
     * Dibuja una cadena de texto usando la fuente bitmap 5x7.
     * @param texto  cadena a dibujar (mayusculas, digitos, ':', ' ', '-')
     * @param x      coordenada NDC del borde izquierdo del texto
     * @param y      coordenada NDC del borde superior del texto
     * @param escala tamano de cada pixel en NDC (ej. 0.006 = pequeno, 0.012 = grande)
     * @param r,g,b  color del texto
     */
    private void dibujarTexto(String texto, float x, float y,
                               float escala, float r, float g, float b) {
        GL20.glUniform3f(uColor, r, g, b);
        GL20.glUniform1f(uAngle, 0.0f);
        float pixW = escala;
        float pixH = escala;
        float cursorX = x;
        for (int ci = 0; ci < texto.length(); ci++) {
            char c = Character.toUpperCase(texto.charAt(ci));
            int[] glyph = BitmapFont.getGlyph(c);
            for (int row = 0; row < 7; row++) {
                int mask = glyph[row];
                for (int col = 0; col < 5; col++) {
                    if ((mask & (1 << (4 - col))) != 0) {
                        float px = cursorX + col * pixW;
                        float py = y - row * pixH;
                        GL20.glUniform2f(uOffset, px + pixW * 0.5f, py - pixH * 0.5f);
                        GL20.glUniform2f(uScale, pixW, pixH);
                        GL30.glBindVertexArray(vaoQuad);
                        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
                    }
                }
            }
            cursorX += 6 * pixW; // 5 cols + 1 gap
        }
    }

    /** Dibuja texto centrado horizontalmente en x. */
    private void dibujarTextoCentrado(String texto, float cx, float y,
                                       float escala, float r, float g, float b) {
        float anchoTotal = texto.length() * 6 * escala;
        dibujarTexto(texto, cx - anchoTotal * 0.5f, y, escala, r, g, b);
    }

    // =========================================================================
    // RENDER PRINCIPAL
    // =========================================================================

    public void render(Bird bird1, Bird bird2, Bird bird3, List<Tuberia> tuberias,
                       boolean started, boolean gameOver,
                       int pJ1, int pJ2, int pJ3,
                       float velocidad, int nivel) {

        tiempoParpadeo += 0.016f;

        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

        // ----- 1. FONDO CON DEGRADADO -----
        // Usar el shader de gradiente (color por vertice, sin uniforms de color).
        GL20.glUseProgram(programaGradiente);
        GL30.glBindVertexArray(vaoFondo);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
        GL30.glBindVertexArray(0);

        // Activar el shader principal para todo lo que viene a continuacion.
        GL20.glUseProgram(programa);
        GL20.glUniform1f(uAngle, 0.0f); // sin rotacion por defecto

        // ----- 2. NUBES -----
        GL20.glUniform3f(uColor, 0.98f, 0.98f, 0.98f);

        for (float[] n : NUBES) {
            float cx = n[0];
            float cy = n[1];
            float rx = n[2];
            float ry = n[3];

            // Base inferior de la nube
            dibujarElipse(cx, cy - ry * 0.15f, rx, ry * 0.75f);

            // Lóbulo izquierdo
            dibujarElipse(
                cx - rx * 0.45f,
                cy,
                rx * 0.48f,
                ry * 0.70f
            );

            // Lóbulo central grande
            dibujarElipse(
                cx,
                cy + ry * 0.10f,
                rx * 0.58f,
                ry * 0.95f
            );

            // Lóbulo derecho
            dibujarElipse(
                cx + rx * 0.45f,
                cy,
                rx * 0.48f,
                ry * 0.70f
            );
        }

        // ----- 3. TUBERIAS CON DETALLE -----
        GL20.glUniform1f(uAngle, 0.0f);
        for (Tuberia t : tuberias) {
            dibujarTuberia(t);
        }

        // ----- 4. SUELO -----
        // Tres bandas: tierra marron (base) + cesped verde + borde oscuro.
        GL20.glUniform1f(uAngle, 0.0f);
        dibujarRect(0f, -0.95f,  2f, 0.10f,  0.55f, 0.35f, 0.12f); // tierra marron
        dibujarRect(0f, -0.88f,  2f, 0.04f,  0.22f, 0.68f, 0.18f); // cesped verde
        dibujarRect(0f, -0.865f, 2f, 0.008f, 0.12f, 0.50f, 0.10f); // borde oscuro del cesped

        // ----- 5. PAJAROS CON PARPADEO -----
        // El parpadeo divide tiempoParpadeo en intervalos de PERIODO_PARPADEO.
        // El bit menos significativo del indice del intervalo alterna 0 y 1,
        boolean blink = ((int)(tiempoParpadeo / PERIODO_PARPADEO) % 2) == 0;

        // Pajaro 1: amarillo. Parpadea al morir.
        if (bird1.vivo) {
            dibujarPajaro(bird1, 0, true);
        } else if (blink) {
            dibujarPajaro(bird1, 0, false);
        }

        // Pajaro 2: rojo.
        if (bird2.vivo) {
            dibujarPajaro(bird2, 1, true);
        } else if (blink) {
            dibujarPajaro(bird2, 1, false);
        }

        // Pajaro 3: verde.
        if (bird3.vivo) {
            dibujarPajaro(bird3, 2, true);
        } else if (blink) {
            dibujarPajaro(bird3, 2, false);
        }

        // ----- 6. OVERLAYS Y HUD -----
        GL20.glUniform1f(uAngle, 0.0f);

        if (!started) {
            // --- PANTALLA DE INICIO ---
            // Panel oscuro central
            dibujarRect(0.0f, 0.05f, 1.6f, 0.90f, 0.05f, 0.08f, 0.15f);

            // Titulo: "FLAPPY BIRD"
            dibujarTextoCentrado("FLAPPY BIRD", 0.0f,  0.38f, 0.014f, 0.98f, 0.85f, 0.20f);
            dibujarTextoCentrado("FLAPPY BIRD", 0.001f, 0.379f, 0.014f, 0.70f, 0.55f, 0.05f); // sombra


            // Instrucciones J1
            dibujarTextoCentrado("J1 - ESPACIO",  0.0f,  0.12f, 0.009f, 0.98f, 0.85f, 0.20f);
            // Instrucciones J2
            dibujarTextoCentrado("J2 - W / ARRIBA", 0.0f,  0.02f, 0.009f, 0.90f, 0.25f, 0.25f);
            // Instrucciones J3
            dibujarTextoCentrado("J3 - E / DERECHA", 0.0f, -0.08f, 0.009f, 0.20f, 0.80f, 0.35f);

            // Linea divisora
            dibujarRect(0.0f, -0.19f, 1.4f, 0.004f, 0.40f, 0.40f, 0.40f);

            // Call to action
            dibujarTextoCentrado("SALTA PARA COMENZAR", 0.0f, -0.25f, 0.009f, 1.0f, 1.0f, 1.0f);

        } else if (gameOver) {
            // --- PANTALLA GAME OVER ---
            // Panel: centro en 0.0, altura 1.0 -> cubre de -0.50 a +0.50
            dibujarRect(0.0f, 0.0f, 1.6f, 1.00f, 0.08f, 0.05f, 0.05f);

            dibujarTextoCentrado("GAME OVER",  0.0f,  0.35f, 0.014f, 0.95f, 0.20f, 0.20f);
            dibujarTextoCentrado("GAME OVER",  0.001f, 0.349f, 0.014f, 0.50f, 0.05f, 0.05f); // sombra

            // Puntajes finales
            dibujarTextoCentrado("PUNTAJES FINALES", 0.0f, 0.20f, 0.009f, 0.90f, 0.90f, 0.90f);

            // J1
            dibujarTexto("J1:", -0.55f, 0.08f, 0.010f, 0.98f, 0.85f, 0.20f);
            dibujarTexto(String.valueOf(pJ1), 0.0f, 0.08f, 0.010f, 1.0f, 1.0f, 1.0f);

            // J2
            dibujarTexto("J2:", -0.55f, -0.04f, 0.010f, 0.90f, 0.25f, 0.25f);
            dibujarTexto(String.valueOf(pJ2), 0.0f, -0.04f, 0.010f, 1.0f, 1.0f, 1.0f);

            // J3
            dibujarTexto("J3:", -0.55f, -0.16f, 0.010f, 0.20f, 0.80f, 0.35f);
            dibujarTexto(String.valueOf(pJ3), 0.0f, -0.16f, 0.010f, 1.0f, 1.0f, 1.0f);

            // Linea
            dibujarRect(0.0f, -0.27f, 1.4f, 0.004f, 0.40f, 0.40f, 0.40f);

            // Instruccion reinicio
            dibujarTextoCentrado("R - REINICIAR", 0.0f, -0.34f, 0.009f, 0.80f, 0.80f, 0.80f);

        } else {
            // --- HUD EN JUEGO ---
            // Fondo semitransparente superior
            dibujarRect(0.0f, 0.90f, 2.0f, 0.18f, 0.05f, 0.05f, 0.08f);

            float hudY    = 0.96f;
            float escHud  = 0.009f;

            // J1 (amarillo)
            dibujarTexto("J1:", -0.90f, hudY, escHud, 0.98f, 0.85f, 0.20f);
            dibujarTexto(String.valueOf(pJ1), -0.72f, hudY, escHud, 1.0f, 1.0f, 1.0f);

            // J2 (rojo)
            dibujarTexto("J2:", -0.35f, hudY, escHud, 0.90f, 0.25f, 0.25f);
            dibujarTexto(String.valueOf(pJ2), -0.17f, hudY, escHud, 1.0f, 1.0f, 1.0f);

            // J3 (verde)
            dibujarTexto("J3:", 0.20f, hudY, escHud, 0.20f, 0.80f, 0.35f);
            dibujarTexto(String.valueOf(pJ3), 0.38f, hudY, escHud, 1.0f, 1.0f, 1.0f);

            // Nivel y velocidad (lado derecho)
            dibujarTexto("NIVEL:" + nivel, 0.55f, hudY, escHud, 0.80f, 0.80f, 0.80f);

            // Velocidad formateada como "VEL:X.XX"
            String velStr = "VEL:" + String.format("%.2f", velocidad);
            dibujarTexto(velStr, 0.55f, hudY - 0.065f, escHud * 0.85f, 0.70f, 0.70f, 0.70f);
        }
    }

    // =========================================================================
    // ELEMENTOS DEL ESCENARIO
    // =========================================================================

    // -------------------------------------------------------------------------
    // ELIPSE (usada para nubes y como base de los circulos del ojo)
    //
    // Aproximacion con GL_TRIANGLE_FAN:
    //   - Vertice 0: centro (cx, cy)
    //   - Vertices 1..N: perimetro parametrico con angulo a = 2*PI*i/N
    //   - Vertice N+1: igual al vertice 1 para cerrar el fan
    //
    // Para una circunferencia: rx == ry.
    // Para una elipse horizontal: rx > ry.
    // -------------------------------------------------------------------------

    private void dibujarElipse(float cx, float cy, float rx, float ry) {
        int seg   = SEGMENTOS_NUBE;
        int total = seg + 2; // centro + N puntos de perimetro + cierre
        float[] v = new float[total * 3];

        // Vertice central del fan.
        v[0] = cx; v[1] = cy; v[2] = 0f;

        for (int i = 0; i <= seg; i++) {
            float a = (float)(2.0 * Math.PI * i / seg);
            v[(i+1)*3]     = cx + (float)Math.cos(a) * rx;
            v[(i+1)*3 + 1] = cy + (float)Math.sin(a) * ry;
            v[(i+1)*3 + 2] = 0f;
        }

        // Los vertices ya estan en NDC finales; uScale debe ser (1,1).
        GL20.glUniform2f(uOffset, 0f, 0f);
        GL20.glUniform2f(uScale,  1f, 1f);
        dibujarForma(v, GL11.GL_TRIANGLE_FAN);
    }

    // -------------------------------------------------------------------------
    // TUBERIA CON DETALLE
    // -------------------------------------------------------------------------

    private void dibujarTuberia(Tuberia t) {
        GL20.glUniform1f(uAngle, 0.0f);

        float gapTop    = t.gapCentroY + (GAP_ALTO * 0.5f);
        float gapBottom = t.gapCentroY - (GAP_ALTO * 0.5f);

        // ---- Mitad SUPERIOR ----
        float altoSup = 1.0f - gapTop;
        if (altoSup > 0.0f) {
            float cy = gapTop + altoSup * 0.5f;
            // Cuerpo
            dibujarRect(t.x, cy, TUBERIA_ANCHO, altoSup, 0.18f, 0.65f, 0.22f);
            // Franja oscura lateral izquierda
            dibujarRect(t.x - TUBERIA_ANCHO * 0.35f, cy,
                        TUBERIA_ANCHO * 0.12f, altoSup, 0.10f, 0.45f, 0.12f);
            // Tapa inferior (apunta hacia el gap)
            dibujarRect(t.x, gapTop + TUBERIA_CAP_ALTO * 0.5f,
                        TUBERIA_CAP_ANCHO, TUBERIA_CAP_ALTO, 0.14f, 0.55f, 0.18f);
        }

        // ---- Mitad INFERIOR ----
        float altoInf = gapBottom + 1.0f;
        if (altoInf > 0.0f) {
            float cy = -1.0f + altoInf * 0.5f;
            // Cuerpo
            dibujarRect(t.x, cy, TUBERIA_ANCHO, altoInf, 0.18f, 0.65f, 0.22f);
            // Franja oscura lateral izquierda
            dibujarRect(t.x - TUBERIA_ANCHO * 0.35f, cy,
                        TUBERIA_ANCHO * 0.12f, altoInf, 0.10f, 0.45f, 0.12f);
            // Tapa superior (apunta hacia el gap)
            dibujarRect(t.x, gapBottom - TUBERIA_CAP_ALTO * 0.5f,
                        TUBERIA_CAP_ANCHO, TUBERIA_CAP_ALTO, 0.14f, 0.55f, 0.18f);
        }
    }

    // =========================================================================
    // PAJARO COMPUESTO
    // =========================================================================

    
    private void dibujarPajaro(Bird bird, int jugador, boolean vivo) {
        float cx = bird.birdX;
        float cy = bird.birdY;

        // Inclinar el pajaro segun su velocidad vertical.
        float angulo = bird.birdVelY / 4.0f;
        if (angulo >  0.5f) angulo =  0.5f;
        if (angulo < -0.5f) angulo = -0.5f;

        // Seleccionar paleta de colores segun estado.
        float[] cuerpo, pico, ala, cola, ojoBorde, ojoPupila /*sombrero*/;

        if (!vivo) {
            // Frame "oscuro" del parpadeo: gris apagado.
            cuerpo    = new float[]{0.45f, 0.45f, 0.45f};
            pico      = new float[]{0.55f, 0.50f, 0.30f};
            ala       = new float[]{0.35f, 0.35f, 0.35f};
            cola      = new float[]{0.30f, 0.30f, 0.30f};
            ojoBorde  = new float[]{0.80f, 0.80f, 0.80f};
            ojoPupila = new float[]{0.15f, 0.15f, 0.15f};
        } else if (jugador == 1) {
            // Jugador 2: rojo.
            cuerpo    = new float[]{0.90f, 0.25f, 0.25f};
            pico      = new float[]{0.95f, 0.60f, 0.10f};
            ala       = new float[]{0.70f, 0.10f, 0.10f};
            cola      = new float[]{0.65f, 0.15f, 0.15f};
            ojoBorde  = new float[]{1.00f, 1.00f, 1.00f};
            ojoPupila = new float[]{0.05f, 0.05f, 0.05f};
        } else if (jugador == 2) {
            // Jugador 3: verde.
            cuerpo    = new float[]{0.20f, 0.80f, 0.35f};
            pico      = new float[]{0.10f, 0.55f, 0.15f};
            ala       = new float[]{0.10f, 0.60f, 0.20f};
            cola      = new float[]{0.08f, 0.50f, 0.15f};
            ojoBorde  = new float[]{1.00f, 1.00f, 1.00f};
            ojoPupila = new float[]{0.05f, 0.05f, 0.05f};
        } else {
            // Jugador 1: amarillo (jugador == 0).
            cuerpo    = new float[]{0.98f, 0.85f, 0.20f};
            pico      = new float[]{0.95f, 0.50f, 0.05f};
            ala       = new float[]{0.80f, 0.65f, 0.05f};
            cola      = new float[]{0.75f, 0.55f, 0.05f};
            ojoBorde  = new float[]{1.00f, 1.00f, 1.00f};
            ojoPupila = new float[]{0.05f, 0.05f, 0.05f};
        }

        // Fijar angulo y posicion una sola vez para todas las partes del pajaro.
        // Cada parte usa uScale distinto, pero comparten uOffset y uAngle.
        GL20.glUniform1f(uAngle,   angulo);
        GL20.glUniform2f(uOffset,  cx, cy);

        // --- COLA ---
        // El cuerpo termina en X=-0.04 (mitad de 0.08).
        // La cola se une ahi y su punta llega a X=-0.08.
        setColor(cola);
        GL20.glUniform2f(uScale, 1.0f, 1.0f);
        dibujarForma(new float[]{
            -0.04f,  0.020f, 0f,
            -0.04f, -0.020f, 0f,
            -0.08f,  0.000f, 0f
        }, GL11.GL_TRIANGLES);

        // --- CUERPO ---
        // El quad base va de -0.5 a +0.5. Con uScale=(0.08, 0.07) queda:
        //   X: -0.5*0.08 = -0.04  hasta  +0.5*0.08 = +0.04
        //   Y: -0.5*0.07 = -0.035 hasta  +0.5*0.07 = +0.035
        setColor(cuerpo);
        GL20.glUniform2f(uScale, 0.08f, 0.07f);
        GL30.glBindVertexArray(vaoQuad);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);

        // --- ALA ---
        // Raiz del ala: borde superior del cuerpo Y=+0.035.
        // Punta: oscila entre Y=+0.060 y Y=+0.085 segun sin(tiempoAla*8).
        // La frecuencia 8 rad/s da un aleteo rapido y visible.
        float oscilacion = (float) Math.sin(bird.tiempoAla * 8.0f);
        float alaPunta   = 0.060f + oscilacion * 0.025f;
        setColor(ala);
        GL20.glUniform2f(uScale, 1.0f, 1.0f);
        dibujarForma(new float[]{
            -0.03f,  0.035f, 0f,
             0.03f,  0.035f, 0f,
             0.00f,  alaPunta, 0f
        }, GL11.GL_TRIANGLES);

        // --- PICO ---
        // El cuerpo termina en X=+0.04. El pico sale de ahi hasta X=+0.08.
        setColor(pico);
        GL20.glUniform2f(uScale, 1.0f, 1.0f);
        dibujarForma(new float[]{
             0.04f,  0.015f, 0f,
             0.04f, -0.015f, 0f,
             0.08f,  0.000f, 0f
        }, GL11.GL_TRIANGLES);

        // --- OJO: borde blanco ---
        // Centro en (0.015, 0.008): zona delantera-superior del cuerpo.
        setColor(ojoBorde);
        dibujarCirculo(0.015f, 0.008f, 0.014f, SEGMENTOS_OJO);

        // --- OJO: pupila negra ---
        // Desplazada +0.004 en X para simular mirada hacia adelante.
        setColor(ojoPupila);
        dibujarCirculo(0.019f, 0.008f, 0.007f, SEGMENTOS_OJO);

        // --- SOMBRERO ---
       
    
        /*setColor(sombrero);
        dibujarRect(cx, (cy + 0.05f), 0.12f, 0.04f, sombrero[0], sombrero[1], sombrero[2]); */

    }

    /**
     * Aproxima un circulo con GL_TRIANGLE_FAN llamando a dibujarElipse con
     * radio igual en ambos ejes.
     * lx, ly: centro en coordenadas locales del pajaro.
     * radio:  radio en NDC.
     *
     * El fan necesita (segmentos + 2) vertices:
     *   [0]       = centro
     *   [1..N]    = perimetro
     *   [N+1]     = cierre (igual al vertice 1 para cerrar el abanico)
     */
    private void dibujarCirculo(float lx, float ly, float radio, int segmentos) {
        int total = segmentos + 2;
        float[] v = new float[total * 3];
        v[0] = lx; v[1] = ly; v[2] = 0f;
        for (int i = 0; i <= segmentos; i++) {
            float a = (float)(2.0 * Math.PI * i / segmentos);
            v[(i + 1) * 3]     = lx + (float)Math.cos(a) * radio;
            v[(i + 1) * 3 + 1] = ly + (float)Math.sin(a) * radio;
            v[(i + 1) * 3 + 2] = 0f;
        }
        // uScale en (1,1): los vertices del circulo ya estan en tamano final.
        GL20.glUniform2f(uScale, 1.0f, 1.0f);
        dibujarForma(v, GL11.GL_TRIANGLE_FAN);
    }



    // =========================================================================
    // HELPERS
    // =========================================================================

    /**
     * Dibuja un rectangulo usando el quad estatico escalado por uScale.
     * Equivale a: posicionar, escalar y colorear el quad base en una llamada.
     */
    private void dibujarRect(float x, float y, float ancho, float alto,
                              float r, float g, float b) {
        GL20.glUniform2f(uOffset, x, y);
        GL20.glUniform2f(uScale, ancho, alto);
        GL20.glUniform3f(uColor, r, g, b);
        GL30.glBindVertexArray(vaoQuad);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
    }

    private void setColor(float[] rgb) {
        GL20.glUniform3f(uColor, rgb[0], rgb[1], rgb[2]);
    }

    // =========================================================================
    // LIMPIEZA
    // =========================================================================

    public void cleanup() {
        GL30.glDeleteVertexArrays(vaoQuad);
        GL15.glDeleteBuffers(vboQuad);
        GL30.glDeleteVertexArrays(vaoDin);
        GL15.glDeleteBuffers(vboDin);
        GL30.glDeleteVertexArrays(vaoFondo);
        GL15.glDeleteBuffers(vboFondo);
        GL20.glDeleteProgram(programa);
        GL20.glDeleteProgram(programaGradiente);
    }
}