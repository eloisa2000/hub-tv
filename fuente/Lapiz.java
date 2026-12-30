package app.hub;

/** Lo minimo para dibujar. Una version usa el Canvas de Android y otra Java2D, para ver la pantalla en el PC. */
interface Lapiz {
    int IZQ = 0, CENTRO = 1, DER = 2;
    /** Pesos de la letra Archivo: 500, 600, 700 y 800 (este ultimo, mas apretado). */
    int MEDIA = 0, SEMI = 1, GRUESA = 2, TITULO = 3;

    void caja(float x, float y, float w, float h, float r, int color);
    void borde(float x, float y, float w, float h, float r, float grosor, int color);
    /** Degradado hacia abajo, o hacia la derecha si es de lado. */
    void degradado(float x, float y, float w, float h, int desde, int hasta, boolean lado);
    /** Un dibujo de Dibujos con su esquina en (x, y). Grosor en unidades del dibujo; 0 lo rellena. */
    void trazo(String d, float x, float y, float escala, float grosor, int color);
    void texto(String t, float x, float y, float tam, int peso, int alinear, int color);
    float ancho(String t, float tam, int peso);
    /** Dibuja la foto actual llenando toda la pantalla (ver Pantalla.recorte). */
    void foto();
    /** La foto desenfocada, solo dentro de esa caja: el fondo de una tarjeta transparente. */
    void vidrio(float x, float y, float w, float h, float r);
    boolean icono(String app, float x, float y, float tam);
}
