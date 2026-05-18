document.addEventListener('DOMContentLoaded', ()=>{

    const priceInput = document.getElementById("reg-quantia");

    priceInput.value = priceInput.valueAsNumber.toFixed(2);

    priceInput.addEventListener("change", function (event) {
    event.target.value = event.target.valueAsNumber.toFixed(2);
    });
});