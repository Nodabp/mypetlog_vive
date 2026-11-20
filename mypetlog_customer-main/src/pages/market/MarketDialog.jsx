import PlaygroundDialog from '../../components/common/PlaygroundDialog.jsx';
export default function MarketDialog({title,message,note,error,busy,onClose,onConfirm,children}) {
 return <PlaygroundDialog title={title} onClose={onClose} busy={busy}>{children}<p className="pg-dialog-message mt-4">{message}</p>{note&&<p className="ps-hint mt-2">{note}</p>}{error&&<p role="alert" className="text-red-800 bg-red-50 rounded-xl p-3 mt-3">{error}</p>}<div className="pg-dialog-actions"><button disabled={busy} className="pg-button pg-button-secondary" onClick={onClose}>닫기</button><button disabled={busy} className="pg-button" onClick={onConfirm}>{busy?'처리 중…':'확인'}</button></div></PlaygroundDialog>;
}
