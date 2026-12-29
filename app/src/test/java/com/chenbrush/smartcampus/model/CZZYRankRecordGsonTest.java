package com.chenbrush.smartcampus.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import org.junit.Test;

import java.util.List;

public class CZZYRankRecordGsonTest {

    @Test
    public void bmobTwoStageParse_preservesLargeStepsInScientificNotation() {
        String response = "[{"
                + "\"objectId\":\"record-1\","
                + "\"studentId\":\"20260001\","
                + "\"nickName\":\"测试同学\","
                + "\"className\":\"软件工程1班\","
                + "\"steps\":188888888,"
                + "\"date\":\"2026-12-29\""
                + "}]";
        Gson gson = new Gson();

        List<?> firstPass = gson.fromJson(
                response,
                new TypeToken<List<?>>() {
                }.getType()
        );
        String itemJson = gson.toJson(firstPass.get(0));

        assertTrue(itemJson.contains("\"steps\":1.88888888E8"));
        CZZYRankRecord record = gson.fromJson(itemJson, CZZYRankRecord.class);
        assertEquals(Integer.valueOf(188888888), record.getSteps());
        assertEquals("record-1", record.getObjectId());
        assertEquals("20260001", record.getStudentId());
    }

    @Test
    public void gsonSerialization_writesStepsAsIntegerForUpload() {
        CZZYRankRecord record = new CZZYRankRecord();
        record.setStudentId("20260001");
        record.setNickName("测试同学");
        record.setClassName("软件工程1班");
        record.setSteps(188888888);
        record.setDate("2026-12-29");

        String json = new Gson().toJson(record);
        JsonObject serialized = new Gson().fromJson(json, JsonObject.class);

        assertFalse(serialized.get(CZZYRankRecord.FIELD_STEPS).getAsString().contains("E"));
        assertEquals(
                188888888L,
                serialized.get(CZZYRankRecord.FIELD_STEPS).getAsLong()
        );
    }

    @Test
    public void cloudStepsAboveIntegerRange_areClampedForDisplayAndRanking() {
        Gson gson = new Gson();
        CZZYRankRecord record = gson.fromJson(
                "{\"steps\":9.007199254740993E15}",
                CZZYRankRecord.class
        );

        assertEquals(Integer.valueOf(Integer.MAX_VALUE), record.getSteps());
    }
}
