import {FailPage} from "./Fail.jsx";

// A bookmarked completion URL is not proof of approval. Reuse the server status flow.
export function Complete() {
    return <FailPage/>;
}
