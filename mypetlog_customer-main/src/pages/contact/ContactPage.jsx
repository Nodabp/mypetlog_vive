import {Link} from 'react-router-dom';

export default function ContactPage(){
 const faqs=[['주문한 상품은 어디에서 확인하나요?','내 정보의 주문 내역에서 상품과 서버에 저장된 주문·결제 상태를 확인할 수 있어요.'],['결제 결과를 확인하지 못했어요.','주문 상세에서 상태를 다시 조회해 주세요. 결과가 확인되기 전에 같은 결제를 반복하지 마세요.'],['반려동물과 배송지를 수정하고 싶어요.','내 정보에서 반려동물과 배송지 정보를 관리할 수 있어요.']];
 return <div className="pg-page pg-form-page"><header className="pg-page-heading"><div><p className="pg-eyebrow">WE ARE HERE TO HELP</p><h1>무엇이 궁금하세요?</h1><p>자주 찾는 안내와 내 정보로 빠르게 이동해 보세요.</p></div></header><section className="pg-faq"><h2>자주 묻는 질문</h2>{faqs.map(([question,answer])=><details key={question}><summary>{question}</summary><p>{answer}</p></details>)}</section><div className="pg-help-links"><Link className="pg-button" to="/mypage/orders">주문 내역</Link><Link className="pg-button pg-button-secondary" to="/mypage">내 정보</Link></div><section className="pg-about-note"><h2>이용 안내</h2><p>이 화면에서는 별도의 문의 양식을 제공하지 않습니다. 주문과 계정 정보는 위 메뉴에서 확인해 주세요.</p><div className="flex gap-4 flex-wrap"><Link to="/terms">이용약관</Link><Link to="/privacy">개인정보처리방침</Link></div></section></div>;
}
