package ca.umontreal.boussole.regles;

/** Mise en forme des nombres dans les messages : 3.0 s'écrit « 3 ». */
public final class Texte {

    private Texte() {
    }

    public static String nombre(double n) {
        return n == Math.rint(n) ? String.valueOf((long) n) : String.valueOf(n).replace('.', ',');
    }
}
