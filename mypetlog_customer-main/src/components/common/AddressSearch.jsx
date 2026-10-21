function AddressSearch({ onComplete }) {
    const handleSearch = () => {
        new window.daum.Postcode({
            oncomplete: function (data) {
                const fullAddress = data.roadAddress || data.jibunAddress;
                const zipCode = data.zonecode;
                onComplete({ fullAddress, zipCode });
            },
        }).open();
    };

    return (
        <button
            type="button"
            onClick={handleSearch}
            className="px-3 py-2 text-white bg-indigo-400 rounded hover:bg-indigo-500 cursor-pointer"
        >
            주소 검색
        </button>
    );
}

export default AddressSearch;