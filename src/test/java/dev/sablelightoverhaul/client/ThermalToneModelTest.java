package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class ThermalToneModelTest {
 @Test void automaticModesAreMutuallyExclusive(){var m=new ThermalToneModel();m.toggleOffset();assertTrue(m.autoOffset);m.toggleGain();assertFalse(m.autoOffset);assertTrue(m.autoGain);m.toggleOffset();assertFalse(m.autoGain);assertTrue(m.autoOffset);}
 @Test void autoOffsetPreservesMeanBeforeClipping(){var m=new ThermalToneModel();m.contrast=2;m.offset=.03;m.toggleOffset();var t=m.coefficients(.25);assertEquals(.28,.25*t.gain()+t.bias(),1e-6);}
 @Test void autoGainUsesMeanOnlyAndIsBounded(){var m=new ThermalToneModel();m.toggleGain();assertEquals(2,m.coefficients(.09).gain(),1e-6);assertEquals(3,m.coefficients(0).gain());assertEquals(.5,m.coefficients(1).gain());}
 @Test void manualKnobsSurviveFullAuto(){var m=new ThermalToneModel();m.contrast=1.7;m.offset=-.04;m.toggleGain();m.coefficients(.1);m.toggleGain();assertEquals(1.7,m.contrast);assertEquals(-.04,m.offset);assertEquals(1.7,m.coefficients(.8).gain(),1e-6);}
 @Test void manualAdjustmentExitsFullAuto(){var m=new ThermalToneModel();m.toggleGain();m.select(ThermalToneModel.Channel.CONTRAST);m.scroll(1);assertFalse(m.autoGain);assertTrue(m.contrast>1);}
 @Test void selectionCanReturnScrollToHotbar(){var m=new ThermalToneModel();m.select(ThermalToneModel.Channel.OFFSET);m.select(ThermalToneModel.Channel.OFFSET);m.scroll(10);assertEquals(ThermalToneModel.Channel.NONE,m.channel);assertEquals(0,m.offset);}
 @Test void invalidAndExtremeInputStayFinite(){var m=new ThermalToneModel();m.select(ThermalToneModel.Channel.CONTRAST);m.scroll(Double.NaN);assertEquals(1,m.contrast);m.scroll(1e9);assertEquals(4,m.contrast);m.scroll(-1e9);assertEquals(.25,m.contrast);m.toggleGain();assertTrue(Float.isFinite(m.coefficients(Double.NaN).gain()));}
}
