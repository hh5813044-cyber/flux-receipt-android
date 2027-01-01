package com.flux.receipt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public final class OrderParserTest {
    @Test
    public void parsesRealGridEnvelopeAndOwnerName() throws Exception {
        String body = "[[\"0\",\"1\",\"订单签收\",\"001\",\"测试1-1\",\"正向\",\"已上传\","
                + "\"\",\"\",\"\",\"\",\"M0220270101004\",\"\",\"零售杭州\",\"\",\"正常\","
                + "\"2027-01-01 14:07:00.0\",\"黄利彬\",\"比亚迪\",\"1.000\",\"\",\"\","
                + "\"SO2701010022\",\"2027-01-01 14:17:38.0\",\"SO2701010022\"]];"
                + "[##########]{'pageIndex':'1','pageSize':'500','pageCount':'1','totalCount':'1'}";

        List<Order> result = OrderParser.parse(body);

        assertEquals(1, result.size());
        Order order = result.get(0);
        assertEquals("测试1-1", order.originalOrderNo);
        assertEquals("比亚迪", order.ownerName);
        assertEquals("SO2701010022", order.orderNo);
        assertEquals("SO2701010022", order.keyId);
        assertEquals("已上传", order.imageStatus);
        assertTrue(order.hasUploadedImage());
    }

    @Test
    public void keepsEveryMatchForExplicitUserSelection() throws Exception {
        String body = "[[\"0\",\"1\",\"发运\",\"001\",\"A-001\",\"正向\",\"未上传\","
                + "\"\",\"\",\"\",\"\",\"W1\",\"\",\"收货方1\",\"\",\"\",\"2027-01-01\","
                + "\"调度员\",\"货主甲\",\"1\",\"\",\"\",\"SO1\",\"\",\"SO1\"],"
                + "[\"0\",\"2\",\"发运\",\"002\",\"A-001\",\"正向\",\"未上传\","
                + "\"\",\"\",\"\",\"\",\"W2\",\"\",\"收货方2\",\"\",\"\",\"2027-01-01\","
                + "\"调度员\",\"货主乙\",\"1\",\"\",\"\",\"SO2\",\"\",\"SO2\"]];[##########]{}";

        List<Order> result = OrderParser.parse(body);

        assertEquals(2, result.size());
        assertEquals("货主甲", result.get(0).ownerName);
        assertEquals("货主乙", result.get(1).ownerName);
        assertFalse(result.get(0).hasUploadedImage());
    }

    @Test
    public void normalizationOnlyTrimsSurroundingWhitespace() {
        assertEquals("000123-A", OrderParser.normalizeInput("  000123-A \r\n"));
        assertEquals("测试1-1", OrderParser.normalizeInput(" 测试1-1 "));
    }
}
