package com.flux.receipt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public final class UserProfileParserTest {
    @Test
    public void parsesUsernameAndLogisticsOrganizationByUserId() throws Exception {
        String body = "[[\"1\",\"5999\",\"上虞\",\"调度经理\",\"华商物流\",\"\",\"上虞恒安业务\","
                + "\"组织限制\",\"\",\"\",\"\",\"\",\"010\",\"\",\"\",\"5999\"]];"
                + "[##########]{'pageIndex':'1','pageSize':'100','pageCount':'1','totalCount':'1'}";

        List<UserProfile> profiles = UserProfileParser.parse(body);

        assertEquals(1, profiles.size());
        UserProfile profile = profiles.get(0);
        assertEquals("5999", profile.userId);
        assertEquals("上虞", profile.userName);
        assertEquals("上虞恒安业务", profile.logisticsOrganization);
        assertEquals("010", profile.permissionOrganizationCode);
        assertEquals("上虞", profile.displayUserName());
        assertEquals("上虞恒安业务", profile.displayLogisticsOrganization());
    }

    @Test
    public void parsesEmptyGridWithoutInventingUser() throws Exception {
        String body = "[];[##########]{'pageIndex':'1','pageSize':'100','pageCount':'0','totalCount':'0'}";
        assertTrue(UserProfileParser.parse(body).isEmpty());
    }
}
