package com.campusplacement.portal.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

public class NoticeDto {

    @NotBlank(message = "title is required")
    @Size(max = 200, message = "title must be at most 200 characters")
    private String title;

    @NotBlank(message = "body is required")
    @Size(max = 4000, message = "body must be at most 4000 characters")
    private String body;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

}
