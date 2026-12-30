package com.example.eoffice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record ReplyReference(
        @Column(name = "reply_to_kind", length = 12) String kind,
        @Column(name = "reply_to_id") Long id
) { }
