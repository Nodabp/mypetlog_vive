package com.mypetlog.mypetlogapi.board.security;
import com.mypetlog.common.core.error.*;
import com.mypetlog.mypetlogapi.member.controller.MemberOwnership;
import com.mypetlog.mypetlogapi.repository.boardRepository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
@Component @RequiredArgsConstructor
public class CommunityOwnership {
 private final MemberOwnership members;
 private final BoardAPIRepository boards;
 private final BoardCommentAPIRepository comments;
 public Long actor(Authentication auth) { return members.currentUserId(auth); }
 public Long author(Authentication auth, Long claimed) {
  Long actor=actor(auth);
  if(claimed!=null && !actor.equals(claimed)) throw new CustomException(ErrorCode.NO_PERMISSION);
  return actor;
 }
 public void board(Authentication auth, Long id) {
  Long actor=actor(auth); positive(id);
  var board=boards.findById(id).orElseThrow(()->new CustomException(ErrorCode.BOARD_NOT_FOUND));
  if(!actor.equals(board.getAuthor().getId())) throw new CustomException(ErrorCode.NO_PERMISSION);
 }
 public void comment(Authentication auth, Long id) {
  Long actor=actor(auth); positive(id);
  var comment=comments.findById(id).orElseThrow(()->new CustomException(ErrorCode.COMMENT_NOT_FOUND));
  if(!actor.equals(comment.getAuthor().getId())) throw new CustomException(ErrorCode.NO_PERMISSION);
 }
 public static void positive(Long id) { if(id==null || id<1) throw new CustomException(ErrorCode.INVALID_INPUT); }
}
