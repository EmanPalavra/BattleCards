(() => {
    const catalogue = document.querySelector('.catalogue');
    if (!catalogue) return;

    let openMenu = null;
    // Enhance the real selects rather than replacing the GET form's names or values.
    function enhanceSelect(select) {
        const wrapper = select.parentElement;
        const label = select.labels[0];
        if (!wrapper || !label || !select.options.length) return;

        const options = Array.from(select.options);
        const trigger = document.createElement('button');
        const menu = document.createElement('ul');
        const value = document.createElement('span');
        const dot = document.createElement('span');
        const arrow = document.createElement('span');
        trigger.type = 'button';
        trigger.id = select.id + '-trigger';
        trigger.className = 'catalogue-dropdown-trigger';
        trigger.setAttribute('role', 'combobox');
        trigger.setAttribute('aria-haspopup', 'listbox');
        trigger.setAttribute('aria-expanded', 'false');
        label.id = select.id + '-label';
        value.id = select.id + '-value';
        value.className = 'catalogue-option-text';
        dot.className = 'catalogue-dot';
        dot.setAttribute('aria-hidden', 'true');
        arrow.className = 'catalogue-chevron';
        arrow.setAttribute('aria-hidden', 'true');
        trigger.append(dot, value, arrow);
        trigger.setAttribute('aria-labelledby', label.id + ' ' + value.id);
        menu.id = select.id + '-listbox';
        menu.className = 'catalogue-dropdown-list';
        menu.setAttribute('role', 'listbox');
        menu.setAttribute('aria-labelledby', label.id);
        menu.hidden = true;
        trigger.setAttribute('aria-controls', menu.id);

        const rows = options.map((option, index) => {
            const row = document.createElement('li');
            row.id = menu.id + '-' + index;
            row.className = 'catalogue-dropdown-option';
            row.dataset.tone = option.dataset.tone || '';
            row.setAttribute('role', 'option');
            const marker = document.createElement('span');
            marker.className = 'catalogue-dot';
            marker.setAttribute('aria-hidden', 'true');
            const text = document.createElement('span');
            text.className = 'catalogue-option-text';
            text.textContent = option.textContent.trim();
            row.append(marker, text);
            row.addEventListener('pointermove', () => setActive(index, false));
            row.addEventListener('click', () => choose(index));
            menu.append(row);
            return row;
        });

        let active = Math.max(0, select.selectedIndex);
        let search = '';
        let lastTyped = 0;
        const api = { wrapper, close };
        const isOpen = () => !menu.hidden;

        function sync() {
            const chosen = Math.max(0, select.selectedIndex);
            value.textContent = options[chosen].textContent.trim();
            trigger.dataset.tone = options[chosen].dataset.tone || '';
            rows.forEach((row, index) => row.setAttribute('aria-selected', String(index === chosen)));
        }
        function setActive(index, scroll = true) {
            active = index;
            rows.forEach((row, i) => row.toggleAttribute('data-active', i === index));
            if (isOpen()) {
                trigger.setAttribute('aria-activedescendant', rows[index].id);
                if (scroll) {
                    const row = rows[index];
                    const top = row.offsetTop;
                    const bottom = top + row.offsetHeight;
                    if (top < menu.scrollTop) menu.scrollTop = top;
                    else if (bottom > menu.scrollTop + menu.clientHeight) menu.scrollTop = bottom - menu.clientHeight;
                }
            }
        }
        function show() {
            if (isOpen()) return;
            if (openMenu && openMenu !== api) openMenu.close();
            wrapper.removeAttribute('data-open-up');
            menu.hidden = false;
            const rect = trigger.getBoundingClientRect();
            // Keep the list in the visible viewport on small laptop and mobile screens.
            if (window.innerHeight - rect.bottom < menu.offsetHeight + 12 &&
                rect.top > window.innerHeight - rect.bottom) {
                wrapper.dataset.openUp = '';
            }
            trigger.setAttribute('aria-expanded', 'true');
            openMenu = api;
            setActive(Math.max(0, select.selectedIndex));
        }
        function close() {
            menu.hidden = true;
            wrapper.removeAttribute('data-open-up');
            trigger.setAttribute('aria-expanded', 'false');
            trigger.removeAttribute('aria-activedescendant');
            if (openMenu === api) openMenu = null;
        }
        function choose(index) {
            select.selectedIndex = index;
            select.dispatchEvent(new Event('change', { bubbles: true }));
            close();
            trigger.focus({ preventScroll: true });
        }
        trigger.addEventListener('click', () => isOpen() ? close() : show());
        trigger.addEventListener('keydown', event => {
            const last = rows.length - 1;
            if (event.key === 'Tab') { close(); return; }
            if (event.key === 'Escape') {
                if (isOpen()) { event.preventDefault(); close(); }
                return;
            }
            if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
                event.preventDefault();
                if (!isOpen()) show();
                else setActive(Math.max(0, Math.min(last, active + (event.key === 'ArrowDown' ? 1 : -1))));
            } else if (event.key === 'Home' || event.key === 'End') {
                event.preventDefault();
                show();
                setActive(event.key === 'Home' ? 0 : last);
            } else if (event.key === 'Enter' || event.key === ' ') {
                event.preventDefault();
                if (isOpen()) choose(active);
                else show();
            } else if (event.key.length === 1 && !event.ctrlKey && !event.altKey && !event.metaKey) {
                event.preventDefault();
                show();
                const now = Date.now();
                search = now - lastTyped > 700 ? event.key : search + event.key;
                lastTyped = now;
                const prefix = search.toLowerCase();
                const match = options.findIndex(option => option.textContent.trim().toLowerCase().startsWith(prefix));
                if (match >= 0) setActive(match);
            }
        });
        select.addEventListener('change', sync);
        // The original select is still submitted, including after history navigation.
        wrapper.append(trigger, menu);
        label.htmlFor = trigger.id;
        select.hidden = true;
        sync();
        window.addEventListener('pageshow', sync);
    }

    catalogue.querySelectorAll('[data-catalogue-select]').forEach(enhanceSelect);
    document.addEventListener('pointerdown', event => {
        if (openMenu && !openMenu.wrapper.contains(event.target)) openMenu.close();
    });
    document.addEventListener('focusin', event => {
        if (openMenu && !openMenu.wrapper.contains(event.target)) openMenu.close();
    });

    const view = catalogue.querySelector('[data-catalogue-view]');
    if (!view) return;
    const key = 'battlecards.catalogue.density';
    function setDensity(value) {
        const density = value === 'compact' ? 'compact' : 'comfortable';
        catalogue.dataset.density = density;
        view.querySelectorAll('[data-density]').forEach(button =>
            button.setAttribute('aria-pressed', String(button.dataset.density === density)));
        try { localStorage.setItem(key, density); } catch (_) { /* Session still works. */ }
    }
    let saved;
    try { saved = localStorage.getItem(key); } catch (_) { /* Storage disabled. */ }
    setDensity(saved);
    view.addEventListener('click', event => {
        const button = event.target.closest('[data-density]');
        if (button) setDensity(button.dataset.density);
    });
    view.hidden = false;
})();
