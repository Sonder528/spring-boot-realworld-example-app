package io.spring.application.article;

import io.spring.application.ArticleQueryService;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.user.User;
import java.util.Optional;
import javax.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@AllArgsConstructor
public class ArticleCommandService {

  private ArticleRepository articleRepository;
  private ArticleQueryService articleQueryService;

  public Article createArticle(@Valid NewArticleParam newArticleParam, User creator) {
    boolean shouldPublish =
        newArticleParam.getPublish() != null && newArticleParam.getPublish();

    if (shouldPublish) {
      checkDuplicatedPublishedTitle(newArticleParam.getTitle(), null);
    }

    Article article =
        new Article(
            newArticleParam.getTitle(),
            newArticleParam.getDescription() != null ? newArticleParam.getDescription() : "",
            newArticleParam.getBody() != null ? newArticleParam.getBody() : "",
            newArticleParam.getTagList() != null
                ? newArticleParam.getTagList()
                : java.util.Collections.emptyList(),
            creator.getId(),
            shouldPublish);
    articleRepository.save(article);
    return article;
  }

  public Article updateArticle(Article article, @Valid UpdateArticleParam updateArticleParam) {
    article.update(
        updateArticleParam.getTitle(),
        updateArticleParam.getDescription(),
        updateArticleParam.getBody());

    if (updateArticleParam.getPublish() != null && updateArticleParam.getPublish()) {
      if (!article.isPublished()) {
        checkDuplicatedPublishedTitle(article.getTitle(), article.getId());
        article.publish();
      }
    }

    articleRepository.save(article);
    return article;
  }

  private void checkDuplicatedPublishedTitle(String title, String excludeArticleId) {
    String slug = Article.toSlug(title);
    Optional<ArticleData> existingArticle = articleQueryService.findBySlug(slug, null);
    if (existingArticle.isPresent()) {
      ArticleData article = existingArticle.get();
      if (article.getPublishedAt() != null && !article.getId().equals(excludeArticleId)) {
        throw new DuplicatedArticleException();
      }
    }
  }
}
