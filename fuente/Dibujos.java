package app.hub;

import java.util.Locale;

/** Iconos propios, en trazos sobre una cuadricula de 24 x 24 (salvo donde se indica). */
final class Dibujos {
    /** Logo de Nuvio a una tinta, relleno: el hueco va en sentido contrario para que quede calado. */
    static final String NUVIO = "M2.52 4.66A3.73 3.73 0 0 1 8.13 1.43L20.79 8.78A3.73 3.73 0 0 1 20.79 15.24L8.13 22.58A3.73 3.73 0 0 1 2.52 19.35zM7.4 8.7L7.4 15.3A1.53 1.53 0 0 0 9.7 16.63L15.42 13.33A1.53 1.53 0 0 0 15.42 10.67L9.7 7.37A1.53 1.53 0 0 0 7.4 8.7zM9.58 10.64A0.64 0.64 0 0 1 10.54 10.09L12.86 11.45A0.64 0.64 0 0 1 12.86 12.55L10.54 13.91A0.64 0.64 0 0 1 9.58 13.36z";
    static final String MANDO = "M7.2 6.5h9.6a4.2 4.2 0 0 1 4.1 3.4l1 5.3a2.6 2.6 0 0 1-4.6 2.1L15.4 15H8.6l-1.9 2.3a2.6 2.6 0 0 1-4.6-2.1l1-5.3a4.2 4.2 0 0 1 4.1-3.4zM8.2 9.1v3.2M6.6 10.7h3.2M15 11.8v.01M17.2 9.7v.01";
    static final String WII_U = "M5.4 6h13.2A3.4 3.4 0 0 1 22 9.4v5.2a3.4 3.4 0 0 1-3.4 3.4H5.4A3.4 3.4 0 0 1 2 14.6V9.4A3.4 3.4 0 0 1 5.4 6zM8.2 9.1h7.6v5.8H8.2zM5.1 10.3v.01M18.9 10.3v.01";
    static final String WII = "M10 2.2h4a2 2 0 0 1 2 2v15.6a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V4.2a2 2 0 0 1 2-2zM12 5.5v2.6M10.7 6.8h2.6M12 11.8v.01M12 17.8v.01";
    static final String SWITCH = "M7.5 6.5h9v11h-9zM7.5 6.5H5.8a3.3 3.3 0 0 0-3.3 3.3v4.4a3.3 3.3 0 0 0 3.3 3.3h1.7M16.5 6.5h1.7a3.3 3.3 0 0 1 3.3 3.3v4.4a3.3 3.3 0 0 1-3.3 3.3h-1.7M5 10v.01M19 14v.01";
    static final String COMPUTADOR = "M5.5 5h13a1 1 0 0 1 1 1v9.5h-15V6a1 1 0 0 1 1-1zM2.5 19h19";
    static final String TV = "M5 7.5h14a2.2 2.2 0 0 1 2.2 2.2v7.6a2.2 2.2 0 0 1-2.2 2.2H5a2.2 2.2 0 0 1-2.2-2.2V9.7A2.2 2.2 0 0 1 5 7.5zM8 3.5l4 4 4-4";
    static final String HDMI = "M4 8h16v5l-2.5 3h-11L4 13zM8 11.5h8";
    /** 20 x 20, 22 x 18 y 16 x 18 (relleno). */
    static final String APPS = cuadro(1.5, 1.5) + cuadro(12, 1.5) + cuadro(1.5, 12) + cuadro(12, 12);
    static final String AJUSTES = "M1.5 4.5h8M16.5 4.5h4M1.5 13.5h4M12.5 13.5h8M16 4.5a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM12 13.5a3 3 0 1 1-6 0 3 3 0 0 1 6 0z";
    static final String ABRIR = "M2 2.2v13.6c0 .8.9 1.3 1.6.9l10.6-6.8c.6-.4.6-1.4 0-1.8L3.6 1.3C2.9.9 2 1.4 2 2.2z";

    /** Relleno, con el triangulo calado. */
    static final String VIDEO = "M6.4 4.8h11.2a4.4 4.4 0 0 1 4.4 4.4v5.6a4.4 4.4 0 0 1-4.4 4.4H6.4A4.4 4.4 0 0 1 2 14.8V9.2a4.4 4.4 0 0 1 4.4-4.4zM9.9 8.5v7l5.9-3.5z";

    private static final String BAJA = "M8 20a3.6 3.6 0 0 1-.3-7.19 4.8 4.8 0 0 1 9.1-.9A4.05 4.05 0 0 1 16.6 20z";
    private static final String ALTA = "M7.4 14a3.6 3.6 0 0 1-.3-7.19 4.8 4.8 0 0 1 9.1-.9A4.05 4.05 0 0 1 16 14z";
    /** Por tipo de Clima: {parte blanca, parte de color}. */
    static final String[][] CIELO = {
            {"", "M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0zM12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"},
            {"", "M20 14.2A8.2 8.2 0 1 1 9.8 4 6.6 6.6 0 0 0 20 14.2z"},
            {BAJA, "M13.6 6.3A3.2 3.2 0 1 1 19.2 8.8M16.7 1.2v1.1M22.3 6.7h-1.1M20.7 2.7l-.8.8M12.7 2.7l.8.8"},
            {BAJA, "M12.3 6.6a5 5 0 0 1 3.5-4.2 4.1 4.1 0 0 0 5.4 5.4 5 5 0 0 1-1.7 2.9"},
            {"M7 18.5a4.25 4.25 0 0 1-.4-8.48 5.6 5.6 0 0 1 10.7-1.1 4.8 4.8 0 0 1-.3 9.58z", ""},
            {ALTA + "M4.5 17.5h15M7.5 21h9", ""},
            {ALTA, "M8.4 17.2l-1 3.4M12.4 17.2l-1 3.4M16.4 17.2l-1 3.4"},
            {ALTA, "M8 17.6v.01M12 17.6v.01M16 17.6v.01M10 21.2v.01M14 21.2v.01"},
            {ALTA, "M12.7 16.2l-2.1 2.9h3l-2.1 2.9"}};

    private Dibujos() { }

    /** El icono sale del nombre que se le puso a la entrada; sin un aparato conocido queda el del cable HDMI. */
    static String aparato(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        if (n.matches(".*\\bwii ?u\\b.*")) return WII_U;
        if (n.matches(".*\\bwii\\b.*")) return WII;
        if (n.matches(".*(switch|nintendo).*")) return SWITCH;
        if (n.matches(".*(play|\\bps ?\\d|xbox|consola|sega|\\bjuegos?\\b).*")) return MANDO;
        if (n.matches(".*(comput|\\bpc\\b|notebook|laptop|\\bmac).*")) return COMPUTADOR;
        if (n.matches(".*(\\btv\\b|\\btele|decodificador|cable).*")) return TV;
        return HDMI;
    }

    private static String cuadro(double x, double y) {
        return "M" + (x + 1.8) + " " + y + "h2.9a1.8 1.8 0 0 1 1.8 1.8v2.9a1.8 1.8 0 0 1-1.8 1.8h-2.9a1.8 1.8 0 0 1-1.8-1.8v-2.9a1.8 1.8 0 0 1 1.8-1.8z";
    }
}
