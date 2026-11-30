package fr.constant.generique.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VideoInfoTest {

    @Test
    void dureeEgaleFramesSurFps() {
        assertEquals(5.0, new VideoInfo(640, 360, 25, 125).durationSeconds(), 1e-9);
    }

    @Test
    void fpsNulNeProvoquePasDeDivisionParZero() {
        assertEquals(0.0, new VideoInfo(640, 360, 0, 125).durationSeconds(), 1e-9);
    }
}
