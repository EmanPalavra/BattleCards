(() => {
  const form = document.querySelector('[data-avatar-form]');
  if (!form) return;

  const picker = form.querySelector('input[type=file]');
  const workspace = form.querySelector('[data-crop-workspace]');
  const canvas = form.querySelector('[data-crop-canvas]');
  const preview = form.querySelector('[data-crop-preview]');
  const ctx = canvas.getContext('2d');
  const previewCtx = preview.getContext('2d');
  const slider = form.querySelector('#avatar-zoom');
  const zoomLabel = form.querySelector('[data-zoom-value]');
  const zoomOut = form.querySelector('[data-zoom-out]');
  const zoomIn = form.querySelector('[data-zoom-in]');
  const reset = form.querySelector('[data-crop-reset]');
  const cancel = form.querySelector('[data-crop-cancel]');
  const save = form.querySelector('[data-crop-save]');
  const error = form.querySelector('[data-avatar-error]');
  const size = canvas.width;
  const pointers = new Map();
  let image = null;
  let zoom = 1;
  let x = 0;
  let y = 0;
  let generation = 0;
  let busy = false;

  if (!ctx || !previewCtx) return;
  const clamp = (value, min, max) => Math.max(min, Math.min(max, value));
  const scale = () => size / Math.min(image.naturalWidth, image.naturalHeight) * zoom;
  const dimensions = () => [image.naturalWidth * scale(), image.naturalHeight * scale()];

  // Crop coordinates are in canvas pixels, independent of the responsive display size.
  function render() {
    if (!image) return;
    const [width, height] = dimensions();
    x = clamp(x, Math.min(0, size - width), 0);
    y = clamp(y, Math.min(0, size - height), 0);
    ctx.fillStyle = '#18232e';
    ctx.fillRect(0, 0, size, size);
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(image, x, y, width, height);
    previewCtx.drawImage(canvas, 0, 0, preview.width, preview.height);
    slider.value = zoom;
    zoomLabel.value = `${Math.round(zoom * 100)}%`;
    zoomOut.disabled = busy || zoom <= 1;
    zoomIn.disabled = busy || zoom >= 4;
  }

  function centerCrop() {
    zoom = 1;
    const [width, height] = dimensions();
    x = (size - width) / 2;
    y = (size - height) / 2;
    render();
  }

  function changeZoom(value, from = {x: size / 2, y: size / 2}, to = from) {
    if (!image || busy) return;
    const oldScale = scale();
    zoom = clamp(value, 1, 4);
    const ratio = scale() / oldScale;
    x = to.x - (from.x - x) * ratio;
    y = to.y - (from.y - y) * ratio;
    render();
  }

  function clearCrop() {
    generation++;
    image = null;
    pointers.clear();
    workspace.hidden = true;
    save.disabled = true;
    canvas.classList.remove('is-dragging');
  }

  picker.addEventListener('change', async () => {
    clearCrop();
    error.textContent = '';
    const file = picker.files[0];
    if (!file) return;
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      error.textContent = 'Choose a JPG or PNG image.';
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      error.textContent = 'Choose an image of 5 MB or less.';
      return;
    }
    const request = generation;
    const url = URL.createObjectURL(file);
    const candidate = new Image();
    try {
      candidate.src = url;
      await candidate.decode();
      if (request !== generation) return;
      const {naturalWidth: width, naturalHeight: height} = candidate;
      if (!width || !height || Math.max(width, height) > 8192 || width * height > 25_000_000) {
        error.textContent = 'Choose an image under 25 megapixels and 8192 pixels per side.';
        return;
      }
      image = candidate;
      centerCrop();
      workspace.hidden = false;
      save.disabled = false;
    } catch {
      if (request === generation) error.textContent = 'This image could not be read. Choose another picture.';
    } finally {
      URL.revokeObjectURL(url);
    }
  });

  slider.addEventListener('input', () => changeZoom(Number(slider.value)));
  zoomOut.addEventListener('click', () => changeZoom(zoom - .15));
  zoomIn.addEventListener('click', () => changeZoom(zoom + .15));
  reset.addEventListener('click', () => { if (image && !busy) centerCrop(); });
  cancel.addEventListener('click', () => {
    clearCrop();
    picker.value = '';
    error.textContent = '';
    picker.focus();
  });

  function point(event) {
    const bounds = canvas.getBoundingClientRect();
    return {x: (event.clientX - bounds.left) * size / bounds.width,
      y: (event.clientY - bounds.top) * size / bounds.height};
  }
  const midpoint = (a, b) => ({x: (a.x + b.x) / 2, y: (a.y + b.y) / 2});
  const distance = (a, b) => Math.hypot(a.x - b.x, a.y - b.y);

  canvas.addEventListener('pointerdown', event => {
    if (!image || busy || event.button !== 0 || pointers.size >= 2) return;
    canvas.setPointerCapture(event.pointerId);
    pointers.set(event.pointerId, point(event));
    canvas.classList.add('is-dragging');
  });
  canvas.addEventListener('pointermove', event => {
    if (!pointers.has(event.pointerId) || busy || !image) return;
    const previous = pointers.get(event.pointerId);
    const next = point(event);
    if (pointers.size === 2) {
      const other = [...pointers].find(([id]) => id !== event.pointerId)[1];
      const oldDistance = distance(previous, other);
      if (oldDistance > 1) {
        changeZoom(zoom * distance(next, other) / oldDistance, midpoint(previous, other), midpoint(next, other));
      }
    } else {
      x += next.x - previous.x;
      y += next.y - previous.y;
      render();
    }
    pointers.set(event.pointerId, next);
  });
  function endPointer(event) {
    pointers.delete(event.pointerId);
    if (!pointers.size) canvas.classList.remove('is-dragging');
  }
  ['pointerup', 'pointercancel', 'lostpointercapture'].forEach(type => canvas.addEventListener(type, endPointer));
  canvas.addEventListener('wheel', event => {
    if (!image || busy) return;
    event.preventDefault();
    changeZoom(zoom * Math.exp(-event.deltaY * .002), point(event));
  }, {passive: false});
  canvas.addEventListener('keydown', event => {
    if (!image || busy) return;
    const step = event.shiftKey ? 25 : 8;
    switch (event.key) {
      case 'ArrowLeft': x -= step; break;
      case 'ArrowRight': x += step; break;
      case 'ArrowUp': y -= step; break;
      case 'ArrowDown': y += step; break;
      case '+': case '=': changeZoom(zoom + .15); break;
      case '-': changeZoom(zoom - .15); break;
      default: return;
    }
    event.preventDefault();
    render();
  });

  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (!image || busy) return;
    busy = true;
    [picker, slider, zoomIn, zoomOut, reset, cancel, save].forEach(control => control.disabled = true);
    save.setAttribute('aria-busy', 'true');
    error.textContent = '';
    try {
      // Only the chosen square is sent; the server still validates and normalizes the JPEG.
      const cropped = await new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', .94));
      if (!cropped) throw new Error('Image encoding failed');
      const response = await fetch(form.action, {
        method: 'POST', headers: {[form.dataset.csrfHeader]: form.dataset.csrfToken}, body: cropped
      });
      if (response.status === 204) {
        window.location.assign(form.dataset.successUrl);
        return;
      }
      if (response.redirected) {
        window.location.assign(response.url);
        return;
      }
      error.textContent = [400, 413, 415].includes(response.status) ? await response.text() : 'Could not save your picture. Please try again.';
    } catch {
      error.textContent = 'Could not save your picture. Check your connection and try again.';
    } finally {
      busy = false;
      [picker, slider, reset, cancel, save].forEach(control => control.disabled = false);
      save.removeAttribute('aria-busy');
      render();
    }
  });
  form.hidden = false;
})();
