package com.bikribook.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "security_answers",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "question_key"}))
public class SecurityAnswer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "question_key", nullable = false, length = 60)
    private String questionKey;

    @Column(nullable = false, length = 100)
    private String answerHash;

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User v) {
        user = v;
    }

    public String getQuestionKey() {
        return questionKey;
    }

    public void setQuestionKey(String v) {
        questionKey = v;
    }

    public String getAnswerHash() {
        return answerHash;
    }

    public void setAnswerHash(String v) {
        answerHash = v;
    }
}
