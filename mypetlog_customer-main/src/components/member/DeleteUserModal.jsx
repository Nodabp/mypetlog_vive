import {useState} from 'react';
import PlaygroundDialog from '../common/PlaygroundDialog.jsx';
export function DeleteUserModal({isOpen,onClose,onConfirm}) {
 const [password,setPassword]=useState('');
 if(!isOpen)return null;
 return <PlaygroundDialog title="회원 탈퇴" onClose={onClose}><p className="pg-dialog-message">정말로 회원 탈퇴하시겠습니까?</p><label className="block mt-4">현재 비밀번호<input type="password" autoComplete="current-password" value={password} onChange={event=>setPassword(event.target.value)} className="block border border-gray-300 rounded-xl p-3 w-full mt-2"/></label><div className="pg-dialog-actions"><button className="pg-button pg-button-secondary" onClick={onClose}>취소</button><button className="pg-button" onClick={()=>onConfirm(password)}>탈퇴</button></div></PlaygroundDialog>;
}
