package com.driftify.service;

import com.driftify.service.auth.OneTimeTokenCleanupResult;

public interface OneTimeTokenCleanupService {

    OneTimeTokenCleanupResult deleteTokensPastRetention();
}
