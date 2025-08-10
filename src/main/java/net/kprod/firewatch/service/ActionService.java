package net.kprod.firewatch.service;

import net.kprod.firewatch.data.WatchedElement;

public interface ActionService {
    void requestActionWhenDown(WatchedElement we);
}
