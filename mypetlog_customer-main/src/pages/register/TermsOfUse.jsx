import {useState} from "react";
import {useNavigate} from "react-router-dom";
import {TERMS_LIST} from "../../data/registerData.js";
import TermsItem from "../../components/register/TermsItem.jsx";


function TermsOfUse() {
    const navigate = useNavigate();
    const [checked, setChecked] = useState({
        all: false,
        terms: false,
        privacy: false,
        marketing: false,
    });

    const [openSection, setOpenSection] = useState("");

    const handleCheck = (key) => {
        const updated = {...checked, [key]: !checked[key]};

        if (key === "all") {
            const newValue = !checked.all;
            TERMS_LIST.forEach(({key}) => {
                updated[key] = newValue;
            });
            updated.all = newValue;
        } else {
            updated.all = TERMS_LIST.every(({key}) => updated[key]);
        }

        setChecked(updated);
    };

    const isRequiredChecked = checked.terms && checked.privacy;

    return (
        <div className="max-w-screen-md mx-auto px-4 py-8">
            <h1 className="text-3xl font-bold text-center mb-8">이용약관</h1>

            <div className="bg-white rounded-lg shadow-lg p-6 space-y-6">
                <label className="flex items-center gap-3">
                    <input
                        type="checkbox"
                        checked={checked.all}
                        onChange={() => handleCheck("all")}
                        className="w-5 h-5"
                    />
                    <span className="font-semibold text-lg">전체 약관에 동의합니다</span>
                </label>

                {TERMS_LIST.map(({key, label, content}) => (
                    <TermsItem
                        key={key}
                        label={label}
                        content={content}
                        checked={checked[key]}
                        onToggle={() => handleCheck(key)}
                        isOpen={openSection === key}
                        onToggleSection={() =>
                            setOpenSection(openSection === key ? "" : key)
                        }
                    />
                ))}

                <button
                        onClick={() => {
                            if (!isRequiredChecked) return;
                            navigate('/signup', {state: {
                                termsAgreements: TERMS_LIST.map(({termCode, key}) => ({termCode, agreed: checked[key]})),
                            }});
                        }}
                        disabled={!isRequiredChecked}
                        className={`w-full py-3 rounded text-lg font-semibold transition t ${
                            isRequiredChecked
                                ? "bg-indigo-500 text-white hover:bg-indigo-700"
                                : "bg-gray-300 text-gray-500 cursor-not-allowed"
                        }`}
                    >
                        동의하고 계속하기
                    </button>
            </div>
        </div>
    );
}

export default TermsOfUse;
