import { createBrowserRouter } from "react-router-dom";
import Market from "../pages/market/Market.jsx";
import MarketDetail from "../pages/market/MarketDetail.jsx";
import MarketForm from "../pages/market/MarketForm.jsx";
import MarketChatList from "../pages/market/MarketChatList.jsx";
import MarketChatRoom from "../pages/market/MarketChatRoom.jsx";
import Layout from "../components/common/Layout.jsx";
import RouteScrollRestoration from "../components/common/RouteScrollRestoration.jsx";
import Home from "../pages/home/Home.jsx";
import Community from "../pages/community/Community.jsx";
import Board from "../pages/community/Board.jsx";
import AddPage from "../pages/community/AddPage.jsx";
import Shop from "../pages/shop/Shop.jsx";
import Product from "../pages/shop/Product.jsx";
import About from "../pages/common/About.jsx";
import ModifyPage from "../pages/community/ModifyPage.jsx";
import Login from "../pages/auth/Login.jsx";
import SignUpPage from "../pages/register/SignUpPage.jsx";
import TermsOfUse from "../pages/register/TermsOfUse.jsx";
import OAuthCallback from "../pages/auth/OAuthCallback.jsx";
import Logout from "../pages/auth/Logout.jsx";
import Cart from "../pages/shop/Cart.jsx";
import MyPage from "../pages/member/Mypage.jsx";
import {Orders, OrderDetail} from "../pages/member/Orders.jsx";
import AddPet from "../pages/addPet/AddPet.jsx";
import ModifyPetInfo from "../pages/modifyPetInfo/ModifyPetInfo.jsx";
import ModifyMyInfo from "../pages/modifyMyInfo/ModifyMyInfo.jsx";
import OrderCheck from "../pages/shop/OrderCheck.jsx";
import ContactPage from "../pages/contact/ContactPage.jsx";
import {CheckoutPage} from "../pages/toss/Checkout.jsx";
import {SuccessPage} from "../pages/toss/Success.jsx";
import {FailPage} from "../pages/toss/Fail.jsx";
import {Complete} from "../pages/toss/Complete.jsx";
import DeliveryInfo from "../pages/member/DeliveryInfo.jsx";
import AddDelivery from "../pages/member/AddDelivery.jsx";
import Error from "../pages/error/Error.jsx";
import TermsOfService from "../pages/contact/TermsOfService.jsx";
import InsuranceGuide from "../pages/insurance/InsuranceGuide.jsx";
import PrivacyPolicy from "../pages/contact/PrivacyPolicy.jsx";


const router = createBrowserRouter([
    { element: <RouteScrollRestoration />, children: [
    {
        element: <Layout />,
        errorElement: <Error errorCode={"404"}/>,
        children: [
            { path: "/", element: <Home /> },
            { path: "/community", element: <Community /> },
            { path: "/community/board/:id", element: <Board /> },
            { path: "/community/addpage", element: <AddPage /> },
            { path: "/community/modifypage/:id", element: <ModifyPage /> },

            { path: "/market", element: <Market /> },
            { path: "/market/new", element: <MarketForm /> },
            { path: "/market/chats", element: <MarketChatList /> },
            { path: "/market/chats/:roomCode", element: <MarketChatRoom /> },
            { path: "/market/:id", element: <MarketDetail /> },
            { path: "/market/:id/edit", element: <MarketForm /> },
            { path: "/shop", element: <Shop />},
            { path: "/shop/product/:id", element: <Product /> },
            { path: "/shop/cart", element: <Cart /> },
            { path: "/shop/order", element: <OrderCheck /> },

            { path: "/toss/checkout", element : <CheckoutPage />},
            { path: "/toss/complete", element : <Complete />},
            { path: "/toss/fail", element : <FailPage />},
            { path: "/toss/success", element : <SuccessPage />},

            { path: "/about", element: <About /> },
            { path: "/signup", element: <SignUpPage /> },
            { path: "/agree", element: <TermsOfUse /> },

            { path: "/contact", element: <ContactPage /> },
            { path: "/privacy", element: <PrivacyPolicy /> },
            { path: "/terms", element: <TermsOfService /> },

            { path: "/mypage", element: <MyPage /> },
            { path: "/mypage/orders", element: <Orders /> },
            { path: "/mypage/orders/:orderId", element: <OrderDetail /> },
            { path: "/mypage/addpet", element: <AddPet /> },
            { path: "/mypage/modifypetinfo/:petId", element: <ModifyPetInfo /> },
            { path: "/pets/:petId/insurance", element: <InsuranceGuide /> },
            { path: "/mypage/modifymyinfo/:userId", element: <ModifyMyInfo /> },
            { path: "/mypage/deliveryinfo/:userId", element: <DeliveryInfo /> },
            { path: "/mypage/adddelivery", element: <AddDelivery /> },

        ],
    },
    { path: "/login", element: <Login />,errorElement: <Error />, },
    { path: "/oauth/callback", element: <OAuthCallback />,errorElement: <Error />, },
    { path: "/logout", element: <Logout />,errorElement: <Error />, },
    ] },
]);

export default router;
