import PlaygroundDialog from '../common/PlaygroundDialog.jsx';
export default function Modal({isOpen,message,onClose,onConfirm,confirmMode=false}) {
 if(!isOpen)return null;
 return <PlaygroundDialog title={confirmMode ? '진행할까요?' : '알려드려요'} onClose={onClose}><p className="pg-dialog-message">{message}</p><div className="pg-dialog-actions">{confirmMode && <button type="button" className="pg-button pg-button-secondary" onClick={onClose}>취소</button>}<button type="button" className="pg-button" onClick={()=>{if(confirmMode)onConfirm?.();onClose();}}>확인</button></div></PlaygroundDialog>;
}
