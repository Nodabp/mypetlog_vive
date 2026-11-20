import PlaygroundDialog from './PlaygroundDialog.jsx';
export default function ConfirmModal({isOpen,onClose,onConfirm,title,message,confirmText='확인',cancelText='취소'}) {
 if(!isOpen)return null;
 return <PlaygroundDialog title={title || '진행할까요?'} onClose={onClose}><p className="pg-dialog-message">{message}</p><div className="pg-dialog-actions"><button type="button" className="pg-button pg-button-secondary" onClick={onClose}>{cancelText}</button><button type="button" className="pg-button" onClick={onConfirm}>{confirmText}</button></div></PlaygroundDialog>;
}
