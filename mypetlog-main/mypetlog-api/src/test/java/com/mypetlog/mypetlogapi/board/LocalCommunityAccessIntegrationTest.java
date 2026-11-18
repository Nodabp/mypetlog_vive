package com.mypetlog.mypetlogapi.board;

import com.mypetlog.entity.board.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.mypetlogapi.board.service.BoardFileService;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalCommunityAccessIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated DB required");}
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    @MockitoSpyBean BoardFileService files;
    @MockitoBean FtpFileUploader uploader;
    TransactionTemplate tx;
    Long actor,other,category,ownBoard,foreignBoard,ownComment,foreignComment;
    String email,ownPath,foreignPath;
    final tools.jackson.databind.ObjectMapper json=new tools.jackson.databind.ObjectMapper();
    @Test void photoReplacementRequiresOwnerAndUsesSingleReplacementOperation()throws Exception {
        var photo=new MockMultipartFile("files","new.png","image/png",new byte[]{1});
        assertEquals(403,mvc.perform(multipart(org.springframework.http.HttpMethod.PUT,"/api/boards/"+foreignBoard+"/files")
                .file(photo).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        verifyNoInteractions(uploader);
        when(uploader.uploadFiles(anyList(),eq("BOARD"),eq(ownBoard))).thenReturn(List.of(UploadResult.builder().fileName("new.png").build()));
        assertEquals(200,mvc.perform(multipart(org.springframework.http.HttpMethod.PUT,"/api/boards/"+ownBoard+"/files")
                .file(photo).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        var order=inOrder(uploader);order.verify(uploader).uploadFiles(anyList(),eq("BOARD"),eq(ownBoard));order.verify(uploader).deleteFile(ownPath);
    }
    @Test void photoReplacementRejectsAnonymousAndOversizedBatch()throws Exception {
        var photo=new MockMultipartFile("files","new.png","image/png",new byte[]{1});
        assertEquals(401,mvc.perform(multipart(org.springframework.http.HttpMethod.PUT,"/api/boards/"+ownBoard+"/files").file(photo)).andReturn().getResponse().getStatus());
        var request=multipart(org.springframework.http.HttpMethod.PUT,"/api/boards/"+ownBoard+"/files").with(user(email).roles("USER"));
        for(int i=0;i<6;i++)request.file(new MockMultipartFile("files","photo"+i+".png","image/png",new byte[]{1}));
        assertEquals(400,mvc.perform(request).andReturn().getResponse().getStatus());verifyNoInteractions(uploader);
    }
    @BeforeEach void fixture(){
        doNothing().when(files).deleteFilesByBoardId(anyLong());clearInvocations(files,uploader);
        tx=new TransactionTemplate(manager);email="community-"+UUID.randomUUID()+"@example.invalid";
        ownPath="test-only/"+UUID.randomUUID()+"/own.png";foreignPath="test-only/"+UUID.randomUUID()+"/foreign.png";
        tx.executeWithoutResult(s->{
            var a=Users.builder().email(email).nickname("Synthetic author").enabled(true).locked(false).build();em.persist(a);actor=a.getId();
            var b=Users.builder().email("other-"+email).nickname("Synthetic other").enabled(true).locked(false).build();em.persist(b);other=b.getId();
            var c=BoardCategory.builder().name("Synthetic category").build();em.persist(c);category=c.getId();
            var own=board(a,c,"Synthetic own");ownBoard=own.getId();var foreign=board(b,c,"Synthetic foreign");foreignBoard=foreign.getId();
            var ca=BoardComment.builder().board(own).author(a).content("Own comment").build();em.persist(ca);ownComment=ca.getId();own.setCommentCount(1L);
            var cb=BoardComment.builder().board(foreign).author(b).content("Foreign comment").build();em.persist(cb);foreignComment=cb.getId();foreign.setCommentCount(1L);
            em.persist(BoardLike.builder().board(foreign).users(b).build());foreign.setLikeCount(1L);
            em.persist(metadata(ownBoard,ownPath));em.persist(metadata(foreignBoard,foreignPath));
        });
    }
    Board board(Users owner,BoardCategory c,String title){var b=Board.builder().author(owner).category(c).title(title).content("Synthetic body").viewCount(0L).likeCount(0L).commentCount(0L).build();em.persist(b);return b;}
    FileUpload metadata(Long boardId,String path){return FileUpload.builder().targetType("board").targetId(boardId).storagePath(path).storageProvider("LOCAL_TEST").publicUrl("/placeholder.png").contentType("image/png").sizeBytes(1L).build();}
    @AfterEach void cleanup(){if(category==null)return;tx.executeWithoutResult(s->{
        db.update("DELETE FROM file_uploads WHERE UPPER(target_type)='BOARD' AND target_id IN (SELECT id FROM boards WHERE category_id=?)",category);
        db.update("UPDATE board_comments SET parent_id=NULL WHERE board_id IN (SELECT id FROM boards WHERE category_id=?)",category);
        db.update("DELETE FROM board_comments WHERE board_id IN (SELECT id FROM boards WHERE category_id=?)",category);
        db.update("DELETE FROM board_likes WHERE board_id IN (SELECT id FROM boards WHERE category_id=?)",category);
        db.update("DELETE FROM boards WHERE category_id=?",category);db.update("DELETE FROM board_categories WHERE id=?",category);db.update("DELETE FROM users WHERE id IN (?,?)",actor,other);
    });}
    String boardBody(Long author,String title){return json.writeValueAsString(Map.of("authorId",author,"categoryId",category,"title",title,"content","Synthetic updated body","viewCount",999,"likeCount",999,"commentCount",999));}
    String commentBody(Long board,Long author,Long parent,String content){var b=new HashMap<String,Object>();b.put("boardId",board);b.put("authorId",author);b.put("parentId",parent);b.put("content",content);return json.writeValueAsString(b);}
    int createComment(String body)throws Exception{return mvc.perform(post("/api/boards/comments").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();}
    @Test void forgedBoardAuthorCannotCreatePost()throws Exception{assertEquals(403,mvc.perform(post("/api/boards").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(boardBody(other,"Forged"))).andReturn().getResponse().getStatus());assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM boards WHERE category_id=?",Integer.class,category));}
    @Test void foreignBoardMutationAndFileDeletionAreForbidden()throws Exception{
        int update=mvc.perform(put("/api/boards/"+foreignBoard).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(boardBody(other,"Tampered"))).andReturn().getResponse().getStatus();
        int deletion=mvc.perform(delete("/api/boards/"+foreignBoard).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        assertAll(()->assertEquals(403,update),()->assertEquals(403,deletion),()->verifyNoInteractions(files));
        assertEquals(403,mvc.perform(delete("/api/boards/"+foreignBoard+"/files").with(user(email).roles("USER"))).andReturn().getResponse().getStatus());verifyNoInteractions(files);
    }
    @Test void genericUploadAndRawPathDeletionCannotBypassOwnership()throws Exception{
        var file=new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1});
        int upload=mvc.perform(multipart("/api/files/upload").file(file).param("targetType","board").param("targetId",foreignBoard.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        int deletion=mvc.perform(delete("/api/files/delete").param("storagePath",foreignPath).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        assertAll(()->assertEquals(403,upload),()->assertEquals(403,deletion),()->verifyNoInteractions(uploader));
    }
    @Test void genericFilesRequireRegisteredOwnedBoardTarget()throws Exception{
        when(uploader.upload(any(),eq("BOARD"),eq(ownBoard))).thenReturn(UploadResult.builder().publicUrl("/synthetic.png").build());
        assertEquals(200,mvc.perform(multipart("/api/files/upload").file(new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1})).param("targetType","board").param("targetId",ownBoard.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        verify(uploader).upload(any(),eq("BOARD"),eq(ownBoard));clearInvocations(uploader);
        assertEquals(400,mvc.perform(multipart("/api/files/upload").file(new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1})).param("targetType","SHOP_REVIEW").param("targetId",ownBoard.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(404,mvc.perform(delete("/api/files/delete").param("storagePath","../unregistered.png").with(user(email).roles("USER"))).andReturn().getResponse().getStatus());verifyNoInteractions(uploader);
    }
    @Test void registeredOwnFilePathIsAuthorized()throws Exception{
        when(uploader.deleteFile(ownPath)).thenReturn(true);
        assertEquals(200,mvc.perform(delete("/api/files/delete").param("storagePath",ownPath).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());verify(uploader).deleteFile(ownPath);
    }
    @Test void lowercaseLegacyBoardMetadataRemainsReadable()throws Exception{
        var result=mvc.perform(get("/api/boards/"+ownBoard+"/files")).andReturn();assertEquals(200,result.getResponse().getStatus());assertEquals(1,json.readTree(result.getResponse().getContentAsString()).size());
    }
    @Test void forgedCommentAndForeignCommentChangesAreForbidden()throws Exception{
        assertEquals(403,createComment(commentBody(ownBoard,other,null,"Forged")));
        assertEquals(403,mvc.perform(put("/api/boards/comments/"+foreignComment).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(commentBody(foreignBoard,other,null,"Tampered"))).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(delete("/api/boards/comments/"+foreignComment).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals("Foreign comment",db.queryForObject("SELECT content FROM board_comments WHERE id=?",String.class,foreignComment));
    }
    @Test void crossBoardReplyIsRejected()throws Exception{assertEquals(400,createComment(commentBody(ownBoard,actor,foreignComment,"Cross board")));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM board_comments WHERE board_id=?",Integer.class,ownBoard));}
    @Test void parentWithRepliesIsPreservedAndReportedAsConflict()throws Exception{
        assertEquals(200,createComment(commentBody(ownBoard,actor,ownComment,"Reply")));
        assertEquals(409,mvc.perform(delete("/api/boards/comments/"+ownComment).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM board_comments WHERE board_id=?",Integer.class,ownBoard));
    }
    @Test void ownCommentCrudKeepsCounterConsistent()throws Exception{
        assertEquals(200,createComment(commentBody(ownBoard,actor,null,"Second comment")));
        assertEquals(2L,db.queryForObject("SELECT comment_count FROM boards WHERE id=?",Long.class,ownBoard));
        assertEquals(200,mvc.perform(put("/api/boards/comments/"+ownComment).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(commentBody(ownBoard,actor,null,"Updated"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(delete("/api/boards/comments/"+ownComment).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(1L,db.queryForObject("SELECT comment_count FROM boards WHERE id=?",Long.class,ownBoard));
    }
    @Test void forgedLikeAndPrivateLikeCheckAreRejected()throws Exception{
        assertEquals(403,mvc.perform(post("/api/boards/"+ownBoard+"/likes").param("userId",other.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(delete("/api/boards/"+foreignBoard+"/likes/"+other).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(401,mvc.perform(get("/api/boards/"+foreignBoard+"/likes/check").param("userId",other.toString())).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(get("/api/boards/"+foreignBoard+"/likes/check").param("userId",other.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void repeatedLikeAndUnlikeAreIdempotent()throws Exception{
        for(int i=0;i<2;i++)assertEquals(200,mvc.perform(post("/api/boards/"+ownBoard+"/likes").param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(1L,db.queryForObject("SELECT like_count FROM boards WHERE id=?",Long.class,ownBoard));
        for(int i=0;i<2;i++)assertEquals(200,mvc.perform(delete("/api/boards/"+ownBoard+"/likes/"+actor).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(0L,db.queryForObject("SELECT like_count FROM boards WHERE id=?",Long.class,ownBoard));
    }
    @Test void ownPostUpdatesCannotOverwriteCounters()throws Exception{
        var created=mvc.perform(post("/api/boards").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(boardBody(actor,"Own creation"))).andReturn();assertEquals(200,created.getResponse().getStatus());
        var data=json.readTree(created.getResponse().getContentAsString()).path("data");assertEquals(0,data.path("likeCount").asLong());assertEquals(0,data.path("commentCount").asLong());
        assertEquals(200,mvc.perform(put("/api/boards/"+ownBoard).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(boardBody(actor,"Updated"))).andReturn().getResponse().getStatus());
        assertEquals(0L,db.queryForObject("SELECT view_count FROM boards WHERE id=?",Long.class,ownBoard));
    }
    @Test void deletingOwnPostRemovesMultipleLikesAndReplyGraph()throws Exception{
        tx.executeWithoutResult(s->{var b=em.find(Board.class,ownBoard);em.persist(BoardLike.builder().board(b).users(em.find(Users.class,actor)).build());em.persist(BoardLike.builder().board(b).users(em.find(Users.class,other)).build());em.persist(BoardComment.builder().board(b).author(em.find(Users.class,other)).parent(em.find(BoardComment.class,ownComment)).content("Reply").build());});
        assertEquals(200,mvc.perform(delete("/api/boards/"+ownBoard).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());verify(files).deleteFilesByBoardId(ownBoard);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM boards WHERE id=?",Integer.class,ownBoard));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM board_likes WHERE board_id=?",Integer.class,ownBoard));
    }
    @Test void privateActivityRequiresAuthentication()throws Exception{
        for(String path:List.of("/api/boards/my","/api/boards/comments/my")){assertEquals(401,mvc.perform(get(path)).andReturn().getResponse().getStatus());assertEquals(200,mvc.perform(get(path).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());}
    }
    @Test void invalidInputsAndCommentSortAreBadRequests()throws Exception{
        assertEquals(400,mvc.perform(post("/api/boards").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(boardBody(actor," "))).andReturn().getResponse().getStatus());
        assertEquals(400,createComment(commentBody(ownBoard,actor,null," ")));
        assertEquals(400,mvc.perform(get("/api/boards/comments/board/"+ownBoard).param("sortBy","unknown")).andReturn().getResponse().getStatus());
        assertEquals(400,mvc.perform(get("/api/boards/popular").param("limit","1000000")).andReturn().getResponse().getStatus());
    }
    @Test void publicReadIncrementsViewsWithoutAllowingArbitraryEdits()throws Exception{
        for(int i=0;i<2;i++)assertEquals(200,mvc.perform(get("/api/boards/"+ownBoard)).andReturn().getResponse().getStatus());
        assertEquals(2L,db.queryForObject("SELECT view_count FROM boards WHERE id=?",Long.class,ownBoard));
        assertEquals(404,mvc.perform(get("/api/boards/9223372036854775807")).andReturn().getResponse().getStatus());
    }
    @Test void deletedFilesAndUnboundedPagingAreRejected()throws Exception{
        db.update("UPDATE file_uploads SET deleted_at=NOW() WHERE storage_path=?",ownPath);
        assertEquals(404,mvc.perform(delete("/api/files/delete").param("storagePath",ownPath).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        var listed=mvc.perform(get("/api/boards/"+ownBoard+"/files")).andReturn();assertEquals(0,json.readTree(listed.getResponse().getContentAsString()).size());
        for(String path:List.of("/api/boards","/api/boards/comments/board/"+ownBoard))for(String size:List.of("0","101"))assertEquals(400,mvc.perform(get(path).param("size",size)).andReturn().getResponse().getStatus());
        verifyNoInteractions(uploader);
    }
    @Test void simultaneousLikesKeepOneRowAndCount()throws Exception{
        var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try{Callable<Integer> request=()->{start.await();return mvc.perform(post("/api/boards/"+ownBoard+"/likes").param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();};var a=pool.submit(request);var b=pool.submit(request);start.countDown();assertEquals(200,a.get(30,TimeUnit.SECONDS));assertEquals(200,b.get(30,TimeUnit.SECONDS));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM board_likes WHERE board_id=?",Integer.class,ownBoard));assertEquals(1L,db.queryForObject("SELECT like_count FROM boards WHERE id=?",Long.class,ownBoard));}finally{pool.shutdownNow();}
    }
}
