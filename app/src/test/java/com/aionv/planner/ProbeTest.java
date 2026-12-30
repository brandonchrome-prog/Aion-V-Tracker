package com.aionv.planner;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProbeTest {
    @Test public void missingIsNotZero() {
        assertEquals("Missing", Probe.format(0,1,null,0));
        assertEquals("Unknown", Probe.format(0,0,0,0));
        assertEquals("Unsupported", Probe.format(1,2,0,0));
        assertEquals("Unavailable", Probe.format(3,3,0,0));
        assertEquals("Invalid", Probe.format(0,1,101,0));
        assertEquals("Invalid", Probe.format(2,1,Float.NaN,0));
        assertTrue(Probe.format(3,1,0,0).startsWith("0.0 km/h"));
    }
    @Test public void unitsAndTimes() {
        assertEquals("80.0% · confirmed 19:00:00", Probe.format(0,1,80,0));
        assertTrue(Probe.format(1,1,321500,0).startsWith("321.5 km "));
        assertTrue(Probe.format(2,1,2250,0).startsWith("2250.0 km "));
        assertTrue(Probe.format(3,1,10,0).startsWith("36.0 km/h "));
        assertTrue(Probe.format(4,1,false,0).startsWith("Unplugged"));
        assertTrue(Probe.format(4,1,true,0).startsWith("Plugged in"));
    }
    @Test public void newSessionClearsResults() {
        int previous=Probe.begin();
        Probe.rows[0]="Old value";
        assertNotEquals(previous,Probe.begin());
        for (String row:Probe.rows) assertEquals("Waiting for car",row);
    }
}
