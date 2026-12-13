/* HTML okuma ekranları sunucuda üretilir. Yazma kuralları REST servislerinde kalır. */
(() => {
  "use strict";
  const entityPaths = {
    book: "books",
    author: "authors",
    category: "categories",
  };
  const fields = {
    book: [
      "title",
      "publishYear",
      "authorId",
      "categoryId",
      "newAuthorFirstName",
      "newAuthorLastName",
      "newCategoryName",
      "description",
    ],
    author: ["firstName", "lastName", "biography"],
    category: ["name"],
  };
  const numericFields = new Set(["publishYear", "authorId", "categoryId"]);

  function setStatus(element, message) {
    element.textContent = message;
    element.hidden = !message;
    if (message) element.focus();
  }

  function clearErrors(form) {
    form.querySelectorAll("[data-error-for]").forEach((element) => {
      element.textContent = "";
    });
    form
      .querySelectorAll("[aria-invalid]")
      .forEach((element) => element.removeAttribute("aria-invalid"));
    setStatus(form.querySelector("[data-form-status]"), "");
  }

  function showErrors(form, error) {
    const messages = [error.message];
    for (const [name, message] of Object.entries(error.fields || {})) {
      const field = form.elements.namedItem(name);
      const label = Array.from(form.querySelectorAll("[data-error-for]")).find(
        (item) => item.dataset.errorFor === name,
      );
      if (label) label.textContent = String(message);
      if (field instanceof HTMLElement && !field.disabled)
        field.setAttribute("aria-invalid", "true");
      // Alan gizliyse veya sunucu yeni bir alan adı döndürürse hata yine özette görünür.
      messages.push(String(message));
    }
    setStatus(
      form.querySelector("[data-form-status]"),
      [...new Set(messages)].join(" "),
    );
  }

  async function readResponse(response) {
    if (response.status === 204) return null;
    const body = await response.json().catch(() => null);
    if (!response.ok) {
      const fallback =
        response.status === 413
          ? "Dosya veya toplam istek boyutu sınırı aşıldı."
          : "İşlem tamamlanamadı. Lütfen tekrar deneyin.";
      const error = new Error(body?.detail || fallback);
      error.fields = body?.errors || {};
      throw error;
    }
    return body;
  }

  function payload(form) {
    const data = new FormData(form);
    const result = {};
    for (const name of fields[form.dataset.entity]) {
      if (!data.has(name)) continue;
      const value = String(data.get(name)).trim();
      result[name] = numericFields.has(name)
        ? value === ""
          ? null
          : Number(value)
        : value;
    }
    return result;
  }

  function requestBody(form) {
    const entity = form.dataset.entity;
    const data = payload(form);
    if (entity === "category")
      return {
        body: JSON.stringify(data),
        headers: { "Content-Type": "application/json" },
      };
    const multipart = new FormData();
    multipart.append(
      entity,
      new Blob([JSON.stringify(data)], { type: "application/json" }),
    );
    const fileName = entity === "book" ? "cover" : "photo";
    const file = form.elements.namedItem(fileName)?.files?.[0];
    if (file) {
      if (file.size > 5 * 1024 * 1024) {
        const error = new Error("Dosya en fazla 5 MiB olabilir.");
        error.fields = { [fileName]: error.message };
        throw error;
      }
      multipart.append(fileName, file);
    }
    // Boundary başlığını tarayıcı üretir; Content-Type elle verilmez.
    return { body: multipart };
  }

  function initializeRelations(form) {
    form.querySelectorAll("[data-relation]").forEach((group) => {
      const update = () => {
        const mode =
          group.querySelector("input[type=radio]:checked")?.value || "existing";
        group.querySelectorAll("[data-mode]").forEach((panel) => {
          panel.hidden = panel.dataset.mode !== mode;
          panel.querySelectorAll("input, select").forEach((input) => {
            input.disabled = panel.hidden;
          });
        });
      };
      group.addEventListener("change", update);
      update();
    });
  }

  function initializeForm(form) {
    initializeRelations(form);
    const button = form.querySelector("[data-submit]");
    button.disabled = false;
    let busy = false;
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      if (busy || !form.reportValidity()) return;
      clearErrors(form);
      busy = true;
      button.disabled = true;
      form.setAttribute("aria-busy", "true");
      const progress = form.querySelector("[data-progress]");
      progress.textContent = "Kaydediliyor…";
      let navigating = false;
      try {
        const request = requestBody(form);
        const response = await fetch(form.dataset.endpoint, {
          method: form.dataset.method,
          ...request,
          headers: { ...request.headers, Accept: "application/json" },
        });
        const result = await readResponse(response);
        if (!Number.isInteger(result?.id) || result.id <= 0)
          throw new Error(
            "Yanıt alınamadı. Kaydı yeniden göndermeden önce listeyi kontrol edin.",
          );
        const path = entityPaths[form.dataset.entity];
        const reused =
          form.dataset.entity === "author" &&
          form.dataset.method === "POST" &&
          response.status === 200;
        navigating = true;
        window.location.assign(
          `/${path}/${result.id}${reused ? "?reused=1" : ""}`,
        );
      } catch (error) {
        if (error instanceof TypeError)
          error.message =
            "Sunucuyla bağlantı kesildi. Kaydetme tamamlanmış olabilir; tekrar göndermeden önce listeyi kontrol edin.";
        showErrors(form, error);
      } finally {
        if (!navigating) {
          busy = false;
          button.disabled = false;
          form.removeAttribute("aria-busy");
          progress.textContent = "";
        }
      }
    });
  }

  function initializeDelete(section) {
    const dialog = section.querySelector("[data-delete-dialog]");
    const open = section.querySelector("[data-delete-open]");
    const cancel = dialog.querySelector("[data-delete-cancel]");
    const confirm = dialog.querySelector("[data-delete-confirm]");
    const error = dialog.querySelector("[data-delete-error]");
    open.disabled = false;
    let busy = false;
    open.addEventListener("click", () => {
      setStatus(error, "");
      dialog.showModal();
      cancel.focus();
    });
    cancel.addEventListener("click", () => dialog.close());
    dialog.addEventListener("cancel", (event) => {
      if (busy) event.preventDefault();
    });
    dialog.addEventListener("close", () => open.focus());
    confirm.addEventListener("click", async () => {
      if (busy) return;
      busy = true;
      confirm.disabled = true;
      cancel.disabled = true;
      confirm.textContent = "Kaldırılıyor…";
      let navigating = false;
      try {
        await readResponse(
          await fetch(dialog.dataset.endpoint, {
            method: "DELETE",
            headers: { Accept: "application/json" },
          }),
        );
        navigating = true;
        window.location.assign(dialog.dataset.returnUrl);
      } catch (failure) {
        setStatus(
          error,
          failure instanceof TypeError
            ? "Bağlantı kesildi. Kaydın durumunu listeden kontrol edin."
            : failure.message,
        );
      } finally {
        if (!navigating) {
          busy = false;
          confirm.disabled = false;
          cancel.disabled = false;
          confirm.textContent = "Evet, kaldır";
        }
      }
    });
  }

  document.querySelectorAll("[data-library-form]").forEach(initializeForm);
  document.querySelectorAll(".management").forEach(initializeDelete);
  const reusedNotice = document.querySelector("[data-reused-notice]");
  if (
    reusedNotice &&
    new URLSearchParams(location.search).get("reused") === "1"
  )
    reusedNotice.hidden = false;
})();
