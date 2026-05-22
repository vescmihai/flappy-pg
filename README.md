# OpenGL Java - Flappy Bird 

#  Integrante

- Vescan Mihai Flaviu

# Controles por Jugador

# Jugador 1 (amarillo)
- SPACE = Saltar

# Jugador 2 (rojo)  
- W o Flecha Arriba = Saltar

# Jugador 3 (verde)  
- E o Flecha Derecha = Saltar

# Globales
- R = Reiniciar (en Game Over)
- ESC = Salir del juego

# Ejecución

```bash
mvn compile exec:exec "-DmainClass=com.graphics.AppFlappyBird"
```

# Cambios Realizados

# Codigo separado en clases

# Nuevas Clases Introducidas

1. `InputManager.java`
   - Gestiona entrada de teclado 
   - Evita inputs duplicados en el mismo frame
   - Soporta dos jugadores con teclas independientes

2. `Bird.java`
   - Encapsula estado y física de UN pájaro
   - Maneja posición X/Y, velocidad, colisiones
   - Cada jugador tiene su pájaro independiente con posición X diferente
   - Incluye animación de aleteo (`tiempoAla`)

3. `Game.java`
   - Lógica central del juego
   - Gestiona dos instancias de `Bird` (una por jugador)
   - Maneja spawn de tuberías, colisiones, puntajes independientes
   - Dificultad progresiva: velocidad y frecuencia de tuberías aumentan con puntos
   - Game Over solo cuando ambos pájaros mueren

4. `Tuberia.java`
   - Entidad para los obstáculos del juego
   - Posición y movimiento independiente

5. `Renderer.java`
   - Centraliza todo el código de renderizado
   - Dibuja ambos pájaros, tuberías, UI
   - Anima aleteo basado en `tiempoAla`

6. `SoundManager.java`
   - Sistema de audio 
   - Reproduce sonido de salto, punto, gameover

7. `BitmapFont.java`
   - Fuente bitmap 5x7 pixeles
