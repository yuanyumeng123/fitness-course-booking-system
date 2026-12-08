package com.jsu.gym.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 注册调查问卷原始答案（表 questionnaire_answer）
 * 每题一行（member_id + question_code 唯一），便于统计分析。
 *
 * @author 龙泽浩 2023400755
 */
@Data
@TableName("questionnaire_answer")
public class QuestionnaireAnswer {

    @TableId(value = "answer_id", type = IdType.AUTO)
    private Long answerId;
    private Long memberId;
    private String questionCode;
    private String answerValue;
    private String answerLabel;
    private LocalDateTime createTime;
}
