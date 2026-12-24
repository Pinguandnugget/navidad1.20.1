package com.navidad;

/** Entidades que reciben animaciones puntuales desde el servidor. */
public interface Animated {
    byte ATTACK = 70, LAUGH = 71, WAVE = 72, GREET = 73, OFFER = 74;

    int animId();

    int animStart();
}
