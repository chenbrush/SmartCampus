package com.chenbrush.smartcampus.model;

import androidx.annotation.Nullable;

/**
 * 当前用户在指定班级、日期下的排行摘要。
 */
public final class RankingSummary {

    private final int rank;
    private final int stepsBehindPrevious;
    private final int firstPlaceSteps;

    private RankingSummary(
            int rank,
            int stepsBehindPrevious,
            int firstPlaceSteps
    ) {
        this.rank = rank;
        this.stepsBehindPrevious = stepsBehindPrevious;
        this.firstPlaceSteps = firstPlaceSteps;
    }

    /**
     * 根据云端聚合结果生成摘要。
     *
     * <p>同分用户共享名次；上一位指步数严格高于当前用户的最近一名。
     * 当前用户已上传，因此榜首步数至少不小于本人步数。</p>
     */
    public static RankingSummary fromCloudValues(
            int higherRankedCount,
            int ownSteps,
            @Nullable Integer previousSteps,
            @Nullable Integer firstPlaceSteps
    ) {
        int safeOwnSteps = Math.max(0, ownSteps);
        int safeHigherCount = Math.max(0, higherRankedCount);
        int stepsBehind = previousSteps == null
                ? 0
                : Math.max(0, previousSteps - safeOwnSteps);
        int safeFirstPlaceSteps = firstPlaceSteps == null
                ? safeOwnSteps
                : Math.max(safeOwnSteps, firstPlaceSteps);
        return new RankingSummary(
                safeHigherCount + 1,
                stepsBehind,
                safeFirstPlaceSteps
        );
    }

    public int getRank() {
        return rank;
    }

    public int getStepsBehindPrevious() {
        return stepsBehindPrevious;
    }

    public int getFirstPlaceSteps() {
        return firstPlaceSteps;
    }

    public boolean isFirstPlace() {
        return rank == 1;
    }
}
