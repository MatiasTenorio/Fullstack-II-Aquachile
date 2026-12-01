package com.duoc.aquachile_backend.ia;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quita del texto del CV los datos que identifican a la persona o que no deben influir en una
 * evaluacion (correo, telefono, RUT, enlaces, direccion, fecha de nacimiento, edad, estado civil,
 * nacionalidad...) antes de enviarlo al servicio de IA externo.
 */
public final class Anonimizador {

    public record Resultado(String texto, int datosOcultados) {
    }

    private static final Pattern CORREO = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern ENLACE = Pattern.compile("(https?://|www\\.)\\S+|\\b(linkedin|github)\\.com/\\S*", Pattern.CASE_INSENSITIVE);
    private static final Pattern RUT = Pattern.compile("\\b\\d{1,2}\\.?\\d{3}\\.?\\d{3}-[\\dkK]\\b");
    // Candidato a telefono: digitos con espacios, guiones o parentesis; luego se confirma que tenga 8 o mas
    private static final Pattern TELEFONO = Pattern.compile("\\+?\\(?\\d[\\d ()-]{6,}\\d");
    // "2018 - 2022" es un rango de anos de experiencia, no un telefono
    private static final Pattern RANGO_ANOS = Pattern.compile("\\d{4}\\s*-\\s*\\d{4}");
    // Lineas tipo "Etiqueta: valor" con datos personales o que no deben influir en la evaluacion
    private static final Pattern LINEA_SENSIBLE = Pattern.compile(
            "(?imu)^[ \\t]*(fecha de nacimiento|nacimiento|edad|estado civil|nacionalidad|direcci[oó]n|domicilio|"
                    + "sexo|g[eé]nero|religi[oó]n|hijos|rut|run|c[eé]dula)[ \\t]*:.*$");
    private static final Pattern NACIMIENTO = Pattern.compile("(?imU)^.*\\b(nacid[oa]|naci[oó])\\b.*$");

    private static final Pattern NOMBRE = Pattern.compile("(?U)(\\p{Lu}[\\p{L}'-]*)(\\s+(de|del|la|las|los|\\p{Lu}[\\p{L}'-]*))*");
    private static final Pattern ENCABEZADO_COMUN = Pattern.compile(
            "(?iU)\\b(curr[ií]culum|vitae|cv|perfil|datos|personales|resumen|profesional|experiencia|antecedentes)\\b");

    private Anonimizador() {
    }

    /** nombreCompleto puede ser null; si viene, cada palabra del nombre se reemplaza por [CANDIDATO]. */
    public static Resultado anonimizar(String texto, String nombreCompleto) {
        if (texto == null) {
            return new Resultado("", 0);
        }
        int[] contador = {0};
        String limpio = texto.replace("\r", "");
        limpio = reemplazar(LINEA_SENSIBLE, limpio, "[DATO PERSONAL OMITIDO]", contador);
        limpio = reemplazar(NACIMIENTO, limpio, "[DATO PERSONAL OMITIDO]", contador);
        limpio = reemplazar(CORREO, limpio, "[CORREO]", contador);
        limpio = reemplazar(ENLACE, limpio, "[ENLACE]", contador);
        limpio = reemplazar(RUT, limpio, "[RUT]", contador);
        limpio = reemplazarTelefonos(limpio, contador);
        // Los CV casi siempre parten con el nombre de la persona, que puede no coincidir con el registrado
        List<String> palabras = palabrasDelNombre(nombreCompleto);
        palabras.addAll(palabrasDelNombre(nombreEnEncabezado(limpio)));
        for (String palabra : palabras) {
            // (?U): \\b reconoce letras con tilde como parte de la palabra ("José", "Ángela")
            Pattern nombre = Pattern.compile("(?iU)\\b" + Pattern.quote(palabra) + "\\b");
            limpio = reemplazar(nombre, limpio, "[CANDIDATO]", contador);
            // Tambien sin tildes ("Munoz" por "Muñoz"), que suele aparecer en correos o archivos
            String sinTildes = sinTildes(palabra);
            if (!sinTildes.equals(palabra)) {
                limpio = reemplazar(Pattern.compile("(?iU)\\b" + Pattern.quote(sinTildes) + "\\b"), limpio, "[CANDIDATO]", contador);
            }
        }
        // Une varios [CANDIDATO] seguidos en uno solo y quita lineas en blanco repetidas
        limpio = limpio.replaceAll("\\[CANDIDATO](\\s+\\[CANDIDATO])+", "[CANDIDATO]")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        return new Resultado(limpio, contador[0]);
    }

    private static String reemplazar(Pattern patron, String texto, String reemplazo, int[] contador) {
        Matcher m = patron.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            contador[0]++;
            m.appendReplacement(salida, Matcher.quoteReplacement(reemplazo));
        }
        m.appendTail(salida);
        return salida.toString();
    }

    private static String reemplazarTelefonos(String texto, int[] contador) {
        Matcher m = TELEFONO.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            String encontrado = m.group();
            long digitos = encontrado.chars().filter(Character::isDigit).count();
            if (digitos >= 8 && !RANGO_ANOS.matcher(encontrado.trim()).matches()) {
                contador[0]++;
                m.appendReplacement(salida, "[TELEFONO]");
            } else {
                m.appendReplacement(salida, Matcher.quoteReplacement(encontrado));
            }
        }
        m.appendTail(salida);
        return salida.toString();
    }

    /** Primera linea del CV si parece un nombre: de 2 a 5 palabras con mayuscula inicial, sin numeros ni simbolos. */
    static String nombreEnEncabezado(String texto) {
        for (String linea : texto.split("\n")) {
            String limpia = linea.strip();
            if (limpia.isEmpty()) {
                continue;
            }
            String[] partes = limpia.split("\\s+");
            boolean pareceNombre = partes.length >= 2 && partes.length <= 5 && limpia.length() <= 60
                    && NOMBRE.matcher(limpia).matches()
                    && !ENCABEZADO_COMUN.matcher(limpia).find();
            return pareceNombre ? limpia : null;
        }
        return null;
    }

    private static List<String> palabrasDelNombre(String nombre) {
        List<String> palabras = new ArrayList<>();
        if (nombre == null) {
            return palabras;
        }
        for (String parte : nombre.trim().split("\\s+")) {
            // Las palabras muy cortas ("de", "la") se dejan: aparecen en cualquier texto
            if (parte.length() >= 3 && !List.of("del", "las", "los").contains(parte.toLowerCase(Locale.ROOT))) {
                palabras.add(parte);
            }
        }
        return palabras;
    }

    private static String sinTildes(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
