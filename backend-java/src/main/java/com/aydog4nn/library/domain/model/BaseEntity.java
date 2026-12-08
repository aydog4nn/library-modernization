package com.aydog4nn.library.domain.model;

import java.time.LocalDateTime;

/** Shared fields from the original C# BaseEntity. Persistence mapping comes next. */
public abstract class BaseEntity {
    private Integer id;
    private LocalDateTime createDate = LocalDateTime.now();
    private boolean active = true;
    private boolean deleted = false;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDateTime getCreateDate() {
        return createDate;
    }

    public void setCreateDate(LocalDateTime createDate) {
        this.createDate = createDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }
}
