package com.chenbrush.smartcampus.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RankingSummaryTest {

    @Test
    public void fromCloudValues_calculatesRankGapAndFirstPlaceSteps() {
        RankingSummary summary = RankingSummary.fromCloudValues(
                4,
                3200,
                3500,
                8800
        );

        assertEquals(5, summary.getRank());
        assertEquals(300, summary.getStepsBehindPrevious());
        assertEquals(8800, summary.getFirstPlaceSteps());
        assertFalse(summary.isFirstPlace());
    }

    @Test
    public void fromCloudValues_firstPlaceHasNoRankGap() {
        RankingSummary summary = RankingSummary.fromCloudValues(
                0,
                9000,
                null,
                9000
        );

        assertEquals(1, summary.getRank());
        assertEquals(0, summary.getStepsBehindPrevious());
        assertEquals(9000, summary.getFirstPlaceSteps());
        assertTrue(summary.isFirstPlace());
    }

    @Test
    public void fromCloudValues_handlesEmptyTopQueryAndStaleSmallerValues() {
        RankingSummary emptyTop = RankingSummary.fromCloudValues(
                0,
                1200,
                null,
                null
        );
        RankingSummary staleTop = RankingSummary.fromCloudValues(
                2,
                500,
                450,
                300
        );

        assertEquals(1200, emptyTop.getFirstPlaceSteps());
        assertEquals(3, staleTop.getRank());
        assertEquals(0, staleTop.getStepsBehindPrevious());
        assertEquals(500, staleTop.getFirstPlaceSteps());
    }
}
