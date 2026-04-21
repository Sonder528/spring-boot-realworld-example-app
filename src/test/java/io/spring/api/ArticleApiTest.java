package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.TestHelper;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.data.ArticleData;
import io.spring.application.data.ProfileData;
import io.spring.core.article.Article;
import io.spring.core.article.ArticleRepository;
import io.spring.core.user.User;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.joda.time.DateTime;
import org.joda.time.format.ISODateTimeFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ArticleApi.class})
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticleApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleQueryService articleQueryService;

  @MockBean private ArticleRepository articleRepository;

  @MockBean ArticleCommandService articleCommandService;

  @Override
  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_read_published_article_success() throws Exception {
    String slug = "test-new-article";
    DateTime time = new DateTime();
    Article article =
        new Article(
            "Test New Article",
            "Desc",
            "Body",
            Arrays.asList("java", "spring", "jpg"),
            user.getId(),
            true);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(article, user);

    when(articleQueryService.findBySlug(eq(slug), eq(null))).thenReturn(Optional.of(articleData));

    RestAssuredMockMvc.when()
        .get("/articles/{slug}", slug)
        .then()
        .statusCode(200)
        .body("article.slug", equalTo(slug))
        .body("article.body", equalTo(articleData.getBody()))
        .body("article.publishedAt", equalTo(org.hamcrest.Matchers.notNullValue()));
  }

  @Test
  public void should_404_if_draft_article_accessed_by_other_user() throws Exception {
    String slug = "test-draft-article";
    User anotherUser = new User("other@test.com", "otheruser", "123", "", "");
    Article draftArticle =
        new Article(
            "Test Draft Article",
            "Desc",
            "Body",
            Arrays.asList("java", "spring", "jpg"),
            anotherUser.getId(),
            false);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(draftArticle, anotherUser);

    when(articleQueryService.findBySlug(eq(slug), eq(null))).thenReturn(Optional.of(articleData));

    RestAssuredMockMvc.when()
        .get("/articles/{slug}", slug)
        .then()
        .statusCode(404);
  }

  @Test
  public void should_allow_author_to_read_own_draft() throws Exception {
    String slug = "test-draft-article";
    Article draftArticle =
        new Article(
            "Test Draft Article",
            "Desc",
            "Body",
            Arrays.asList("java", "spring", "jpg"),
            user.getId(),
            false);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(draftArticle, user);

    when(articleQueryService.findBySlug(eq(slug), eq(user))).thenReturn(Optional.of(articleData));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .get("/articles/{slug}", slug)
        .then()
        .statusCode(200)
        .body("article.slug", equalTo(slug))
        .body("article.publishedAt", equalTo(null));
  }

  @Test
  public void should_404_if_article_not_found() throws Exception {
    when(articleQueryService.findBySlug(anyString(), any())).thenReturn(Optional.empty());
    RestAssuredMockMvc.when().get("/articles/not-exists").then().statusCode(404);
  }

  @Test
  public void should_update_article_content_success() throws Exception {
    List<String> tagList = Arrays.asList("java", "spring", "jpg");

    Article originalArticle =
        new Article("old title", "old description", "old body", tagList, user.getId());

    Article updatedArticle =
        new Article("new title", "new description", "new body", tagList, user.getId());

    Map<String, Object> updateParam =
        prepareUpdateParam(
            updatedArticle.getTitle(), updatedArticle.getBody(), updatedArticle.getDescription());

    ArticleData updatedArticleData =
        TestHelper.getArticleDataFromArticleAndUser(updatedArticle, user);

    when(articleRepository.findBySlug(eq(originalArticle.getSlug())))
        .thenReturn(Optional.of(originalArticle));
    when(articleCommandService.updateArticle(eq(originalArticle), any()))
        .thenReturn(updatedArticle);
    when(articleQueryService.findBySlug(eq(updatedArticle.getSlug()), eq(user)))
        .thenReturn(Optional.of(updatedArticleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(updateParam)
        .when()
        .put("/articles/{slug}", originalArticle.getSlug())
        .then()
        .statusCode(200)
        .body("article.slug", equalTo(updatedArticleData.getSlug()));
  }

  @Test
  public void should_get_403_if_not_author_to_update_article() throws Exception {
    String title = "new-title";
    String body = "new body";
    String description = "new description";
    Map<String, Object> updateParam = prepareUpdateParam(title, body, description);

    User anotherUser = new User("test@test.com", "test", "123123", "", "");

    Article article =
        new Article(
            title, description, body, Arrays.asList("java", "spring", "jpg"), anotherUser.getId());

    DateTime time = new DateTime();
    ArticleData articleData =
        new ArticleData(
            article.getId(),
            article.getSlug(),
            article.getTitle(),
            article.getDescription(),
            article.getBody(),
            false,
            0,
            time,
            time,
            time,
            Arrays.asList("joda"),
            new ProfileData(
                anotherUser.getId(),
                anotherUser.getUsername(),
                anotherUser.getBio(),
                anotherUser.getImage(),
                false));

    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
    when(articleQueryService.findBySlug(eq(article.getSlug()), eq(user)))
        .thenReturn(Optional.of(articleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(updateParam)
        .when()
        .put("/articles/{slug}", article.getSlug())
        .then()
        .statusCode(403);
  }

  @Test
  public void should_delete_article_success() throws Exception {
    String title = "title";
    String body = "body";
    String description = "description";

    Article article =
        new Article(title, description, body, Arrays.asList("java", "spring", "jpg"), user.getId());
    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));

    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}", article.getSlug())
        .then()
        .statusCode(204);

    verify(articleRepository).remove(eq(article));
  }

  @Test
  public void should_403_if_not_author_delete_article() throws Exception {
    String title = "new-title";
    String body = "new body";
    String description = "new description";

    User anotherUser = new User("test@test.com", "test", "123123", "", "");

    Article article =
        new Article(
            title, description, body, Arrays.asList("java", "spring", "jpg"), anotherUser.getId());

    when(articleRepository.findBySlug(eq(article.getSlug()))).thenReturn(Optional.of(article));
    given()
        .header("Authorization", "Token " + token)
        .when()
        .delete("/articles/{slug}", article.getSlug())
        .then()
        .statusCode(403);
  }

  @Test
  public void should_publish_draft_article() throws Exception {
    List<String> tagList = Arrays.asList("java", "spring", "jpg");

    Article draftArticle =
        new Article("draft title", "draft description", "draft body", tagList, user.getId(), false);

    Article publishedArticle =
        new Article("draft title", "draft description", "draft body", tagList, user.getId(), true);

    Map<String, Object> updateParam = prepareUpdateParam(null, null, null, true);

    ArticleData publishedArticleData =
        TestHelper.getArticleDataFromArticleAndUser(publishedArticle, user);

    when(articleRepository.findBySlug(eq(draftArticle.getSlug())))
        .thenReturn(Optional.of(draftArticle));
    when(articleCommandService.updateArticle(eq(draftArticle), any()))
        .thenReturn(publishedArticle);
    when(articleQueryService.findBySlug(eq(publishedArticle.getSlug()), eq(user)))
        .thenReturn(Optional.of(publishedArticleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(updateParam)
        .when()
        .put("/articles/{slug}", draftArticle.getSlug())
        .then()
        .statusCode(200)
        .body("article.publishedAt", equalTo(org.hamcrest.Matchers.notNullValue()));
  }

  private HashMap<String, Object> prepareUpdateParam(
      final String title, final String body, final String description) {
    return prepareUpdateParam(title, body, description, null);
  }

  private HashMap<String, Object> prepareUpdateParam(
      final String title, final String body, final String description, final Boolean publish) {
    return new HashMap<String, Object>() {
      {
        put(
            "article",
            new HashMap<String, Object>() {
              {
                if (title != null) {
                  put("title", title);
                }
                if (body != null) {
                  put("body", body);
                }
                if (description != null) {
                  put("description", description);
                }
                if (publish != null) {
                  put("publish", publish);
                }
              }
            });
      }
    };
  }
}
