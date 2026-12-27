package com.pulsia.vitals;

import com.pulsia.vitals.VitalsMessageParser.Glucose;
import com.pulsia.vitals.VitalsMessageParser.Pressure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class VitalsMessageParserTest {

    @Test
    void pressureFormats() {
        assertThat(VitalsMessageParser.parse("120/80")).contains(new Pressure(120, 80, null));
        assertThat(VitalsMessageParser.parse(" 135 / 85 mmHg ")).contains(new Pressure(135, 85, null));
        assertThat(VitalsMessageParser.parse("118-92 en reposo")).contains(new Pressure(118, 92, "en reposo"));
        assertThat(VitalsMessageParser.parse("Presión: 110/70, después de caminar"))
                .contains(new Pressure(110, 70, "después de caminar"));
    }

    @Test
    void glucoseFormatsAndMoments() {
        assertThat(VitalsMessageParser.parse("95")).contains(new Glucose(95, null, null));
        assertThat(VitalsMessageParser.parse("95 ayunas")).contains(new Glucose(95, GlucoseMoment.FASTING, null));
        assertThat(VitalsMessageParser.parse("glucosa 140 post comida"))
                .contains(new Glucose(140, GlucoseMoment.AFTER_MEAL, null));
        assertThat(VitalsMessageParser.parse("110 mg/dl antes de dormir"))
                .contains(new Glucose(110, GlucoseMoment.BEDTIME, null));
        assertThat(VitalsMessageParser.parse("100 antes del almuerzo"))
                .contains(new Glucose(100, GlucoseMoment.BEFORE_MEAL, null));
        assertThat(VitalsMessageParser.parse("150 después de comer, me sentí mareado"))
                .contains(new Glucose(150, GlucoseMoment.AFTER_MEAL, "después de comer, me sentí mareado"));
        assertThat(VitalsMessageParser.parse("90 me sentí bien")).contains(new Glucose(90, null, "me sentí bien"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"hola", "", "a las 8 tomé la pastilla", "120/", "/80", "1/2/3"})
    void unrecognizedMessages(String text) {
        assertThat(VitalsMessageParser.parse(text)).isEmpty();
    }
}
