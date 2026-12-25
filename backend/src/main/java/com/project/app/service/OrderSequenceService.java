package com.project.app.service;

import java.time.LocalDate;

public interface OrderSequenceService {

    int nextOrderNo(LocalDate orderDate);

    String formatOrderNo(int orderNo);
}
