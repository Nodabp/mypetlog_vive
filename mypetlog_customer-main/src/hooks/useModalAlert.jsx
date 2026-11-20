import {useState} from 'react';
import Modal from '../components/community/Modal.jsx';
export function useModalAlert() {
 const [isOpen,setIsOpen]=useState(false);
 const [message,setMessage]=useState('');
 const showAlert=message=>{setMessage(message);setIsOpen(true);};
 const AlertModal=()=> <Modal isOpen={isOpen} message={message} onClose={()=>setIsOpen(false)}/>;
 return {showAlert,AlertModal};
}
