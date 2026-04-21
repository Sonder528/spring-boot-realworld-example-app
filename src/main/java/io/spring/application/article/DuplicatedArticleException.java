package io.spring.application.article;

@SuppressWarnings("serial")
public class DuplicatedArticleException extends RuntimeException {
  public DuplicatedArticleException() {
    super("article name exists");
  }
}
