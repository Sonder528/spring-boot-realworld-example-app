package io.spring.api;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static java.util.Arrays.asList;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import io.spring.JacksonCustomizations;
import io.spring.TestHelper;
import io.spring.api.security.WebSecurityConfig;
import io.spring.application.ArticleQueryService;
import io.spring.application.article.ArticleCommandService;
import io.spring.application.article.DuplicatedArticleException;
import io.spring.application.data.ArticleData;
import io.spring.core.article.Article;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ArticlesApi.class})
@Import({WebSecurityConfig.class, JacksonCustomizations.class})
public class ArticlesApiTest extends TestWithCurrentUser {
  @Autowired private MockMvc mvc;

  @MockBean private ArticleQueryService articleQueryService;

  @MockBean private ArticleCommandService articleCommandService;

  @Override
  @BeforeEach
  public void setUp() throws Exception {
    super.setUp();
    RestAssuredMockMvc.mockMvc(mvc);
  }

  @Test
  public void should_create_draft_article_by_default() throws Exception {
    String title = "How to train your dragon";
    String description = "Ever wonder how?";
    String body = "You have to believe";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, false);

    Article draftArticle = new Article(title, description, body, tagList, user.getId(), false);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(draftArticle, user);

    when(articleCommandService.createArticle(any(), any())).thenReturn(draftArticle);
    when(articleQueryService.findById(any(), any())).thenReturn(Optional.of(articleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.title", equalTo(title))
        .body("article.publishedAt", equalTo(null));

    verify(articleCommandService).createArticle(any(), any());
  }

  @Test
  public void should_create_published_article_when_publish_is_true() throws Exception {
    String title = "How to train your dragon";
    String description = "Ever wonder how?";
    String body = "You have to believe";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, true);

    Article publishedArticle = new Article(title, description, body, tagList, user.getId(), true);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(publishedArticle, user);

    when(articleCommandService.createArticle(any(), any())).thenReturn(publishedArticle);
    when(articleQueryService.findById(any(), any())).thenReturn(Optional.of(articleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .prettyPeek()
        .then()
        .statusCode(200)
        .body("article.title", equalTo(title))
        .body("article.publishedAt", equalTo(org.hamcrest.Matchers.notNullValue()));

    verify(articleCommandService).createArticle(any(), any());
  }

  @Test
  public void should_allow_draft_without_body_or_description() throws Exception {
    String title = "How to train your dragon";
    String description = "";
    String body = "";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, false);

    Article draftArticle = new Article(title, description, body, tagList, user.getId(), false);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(draftArticle, user);

    when(articleCommandService.createArticle(any(), any())).thenReturn(draftArticle);
    when(articleQueryService.findById(any(), any())).thenReturn(Optional.of(articleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .then()
        .statusCode(200);
  }

  @Test
  public void should_reject_published_article_without_body_or_description() throws Exception {
    String title = "How to train your dragon";
    String description = "";
    String body = "";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, true);

    when(articleCommandService.createArticle(any(), any()))
        .thenThrow(new DuplicatedArticleException());

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .prettyPeek()
        .then()
        .statusCode(422);
  }

  @Test
  public void should_reject_duplicated_title_when_publishing() {
    String title = "How to train your dragon";
    String description = "Ever wonder how?";
    String body = "You have to believe";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, true);

    when(articleCommandService.createArticle(any(), any()))
        .thenThrow(new DuplicatedArticleException());

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .prettyPeek()
        .then()
        .statusCode(422);
  }

  @Test
  public void should_allow_draft_with_same_title_as_other_draft() {
    String title = "How to train your dragon";
    String description = "Ever wonder how?";
    String body = "You have to believe";
    List<String> tagList = asList("reactjs", "angularjs", "dragons");
    Map<String, Object> param = prepareParam(title, description, body, tagList, false);

    Article draftArticle = new Article(title, description, body, tagList, user.getId(), false);
    ArticleData articleData = TestHelper.getArticleDataFromArticleAndUser(draftArticle, user);

    when(articleCommandService.createArticle(any(), any())).thenReturn(draftArticle);
    when(articleQueryService.findById(any(), any())).thenReturn(Optional.of(articleData));

    given()
        .contentType("application/json")
        .header("Authorization", "Token " + token)
        .body(param)
        .when()
        .post("/articles")
        .then()
        .statusCode(200);
  }

  private HashMap<String, Object> prepareParam(
      final String title,
      final String description,
      final String body,
      final List<String> tagList,
      final Boolean publish) {
    return new HashMap<String, Object>() {
      {
        put(
            "article",
            new HashMap<String, Object>() {
              {
                put("title", title);
                put("description", description);
                put("body", body);
                put("tagList", tagList);
                if (publish != null) {
                  put("publish", publish);
                }
              }
            });
      }
    };
  }
}
