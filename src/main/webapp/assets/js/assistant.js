(() => {
    const form = document.getElementById("assistant-question-form");
    const messages = document.querySelector(".chat-messages");

    if (messages) {
        messages.scrollTop = messages.scrollHeight;
    }

    if (!form) {
        return;
    }

    const question = form.querySelector("textarea[name='question']");
    const submitButton = form.querySelector("button[type='submit']");

    if (!question || !submitButton) {
        return;
    }

    const resizeQuestion = () => {
        question.style.height = "auto";
        question.style.height = `${Math.min(question.scrollHeight, 150)}px`;
    };

    question.addEventListener("input", resizeQuestion);
    question.addEventListener("keydown", event => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
            event.preventDefault();
            form.requestSubmit();
        }
    });

    form.addEventListener("submit", event => {
        if (form.dataset.submitting === "true") {
            event.preventDefault();
            return;
        }

        if (!form.checkValidity()) {
            return;
        }

        form.dataset.submitting = "true";
        form.setAttribute("aria-busy", "true");
        question.readOnly = true;
        submitButton.disabled = true;
        submitButton.textContent = submitButton.dataset.loadingLabel || "Envoi…";
    });

    resizeQuestion();
    question.focus({preventScroll: true});
})();
