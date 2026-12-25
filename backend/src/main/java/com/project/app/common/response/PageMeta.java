package com.project.app.common.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageMeta {

    private int page;
    private int size;
    private long totalItems;
    private int totalPages;
}
