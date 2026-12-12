package rs.sep.parking.vehicle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleTest {

    @Test
    void normalizesCaseAndWhitespace() {
        assertThat(Vehicle.normalize("bg 123 ab")).isEqualTo("BG-123-AB");
        assertThat(Vehicle.normalize("  ns999zz  ")).isEqualTo("NS999ZZ");
    }

    @Test
    void treatsDifferentSeparatorsAsDifferentPlates() {
        assertThat(Vehicle.normalize("bg123ab")).isEqualTo("BG123AB");
        assertThat(Vehicle.normalize("BG-123-AB")).isEqualTo("BG-123-AB");
        assertThat(Vehicle.normalize("bg123ab")).isNotEqualTo(Vehicle.normalize("BG-123-AB"));
    }

    @Test
    void rejectsBlankOrTooShortOrInvalidCharacters() {
        assertThatThrownBy(() -> Vehicle.normalize(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Vehicle.normalize("A")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Vehicle.normalize("BG!123")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Vehicle.normalize("A".repeat(17))).isInstanceOf(IllegalArgumentException.class);
    }
}
