package net.kprod.firewatch.service;

import net.kprod.firewatch.data.WatchResult;
import net.kprod.firewatch.data.WatchedElement;

public interface AlertService {
    void sendCheckAlert(WatchedElement cc, WatchResult cr);
}
