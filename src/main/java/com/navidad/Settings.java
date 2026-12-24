package com.navidad;

import java.util.List;

/** Todos los valores que se pueden cambiar desde el menu de administrador. */
public final class Settings {
    public record Def(String tab, String key, String label, double value, double min, double max) {
        public double clamp(double v) {
            return Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : value;
        }
    }

    public static final List<Def> ALL = List.of(
            new Def("evento", "duracion", "Duración total (min)", 210, 20, 600),
            new Def("evento", "intervalo", "Minutos entre oleadas", 6, 1, 60),
            new Def("evento", "regalos", "Regalos por oleada", 12, 1, 40),
            new Def("evento", "radio", "Radio de la lluvia", 30, 5, 48),
            new Def("evento", "max_regalos", "Máx. regalos en el suelo", 60, 10, 200),
            new Def("evento", "dorado_cada", "Dorado cada N oleadas (0=no)", 4, 0, 50),
            new Def("evento", "ticket_prob", "Prob. ticket disponible %", 15, 0, 100),
            new Def("evento", "duende_regalo", "Duende bueno: regalo %", 35, 0, 100),
            new Def("evento", "duende_espera", "Duende bueno: espera (min)", 10, 0, 120),
            new Def("jefe", "jefe_vida", "Vida efectiva", 1850, 20, 100000),
            new Def("jefe", "jefe_danio", "Daño de golpe", 16, 1, 200),
            new Def("jefe", "jefe_armadura", "Armadura", 10, 0, 30),
            new Def("jefe", "jefe_velocidad", "Velocidad %", 100, 20, 300),
            new Def("jefe", "jefe_nova", "Daño explosión del bastón", 10, 0, 200),
            new Def("jefe", "jefe_habilidad", "Segundos entre ataques", 8, 3, 60),
            new Def("jefe", "jefe_duendes", "Máx. duendes invocados", 8, 0, 30),
            new Def("jefe", "jefe_dash", "Dash: bloques que lanza", 10, 0, 30),
            new Def("jefe", "jefe_mordida_seg", "Mordida: duración (s)", 12, 3, 30),
            new Def("jefe", "jefe_mordida_cada", "Mordida: s entre golpes", 1.5, 0.5, 10),
            new Def("duendes", "elfo_vida", "Duende malo: vida", 24, 1, 1000),
            new Def("duendes", "elfo_danio", "Duende malo: daño", 3, 0, 100),
            new Def("duendes", "elfo_velocidad", "Duende malo: velocidad %", 100, 20, 250),
            new Def("duendes", "maldicion_seg", "Maldición: segundos", 30, 0, 600),
            new Def("duendes", "maldicion_danio", "Maldición: daño por golpe", 1, 0, 20),
            new Def("duendes", "maldicion_mala", "Maldito: regalo malo %", 50, 0, 100),
            new Def("mobs", "mob_vida", "Mobs de regalo: vida %", 100, 10, 1000),
            new Def("mobs", "mob_danio", "Mobs de regalo: daño %", 100, 0, 1000),
            new Def("mobs", "mob_elfo", "Que sea duende malo %", 30, 0, 100),
            new Def("mobs", "jefes_regalo", "Wither/Warden (1=sí 0=no)", 1, 0, 1),
            new Def("premios", "copo_prob", "Copos: probabilidad %", 50, 0, 100),
            new Def("premios", "copo_min", "Copos: mínimo", 1, 1, 64),
            new Def("premios", "copo_max", "Copos: máximo", 3, 1, 64),
            new Def("premios", "estrella_prob", "Estrella: probabilidad %", 1, 0, 100),
            new Def("premios", "oro_diamantes", "Dorado: diamantes", 8, 0, 64),
            new Def("premios", "oro_netherite", "Dorado: scrap netherite", 2, 0, 64),
            new Def("premios", "oro_manzanas", "Dorado: manzanas encantadas", 1, 0, 64),
            new Def("premios", "casa_prob", "Regalo en casas %", 50, 0, 100),
            new Def("premios", "peso_mobs", "Peso de \"sale un mob\"", 10, 0, 10000));

    private Settings() {
    }
}
