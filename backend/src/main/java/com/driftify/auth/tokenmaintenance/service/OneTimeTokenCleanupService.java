package com.driftify.auth.tokenmaintenance.service;

import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupResult;

public interface OneTimeTokenCleanupService {

    OneTimeTokenCleanupResult deleteTokensPastRetention();
}
