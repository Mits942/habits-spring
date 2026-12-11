// A szokás űrlap típusfüggő mezőinek megjelenítése (céltípus, gyakoriság szerint).
// JavaScript nélkül minden mező látszik, és a szerveroldali validáció ugyanúgy működik.
document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('habit-form');
    if (!form) {
        return;
    }
    const update = () => {
        form.querySelectorAll('[data-show-when]').forEach(block => {
            const select = form.querySelector(`[data-toggle="${block.dataset.showWhen}"]`);
            const visible = block.dataset.values.split(' ').includes(select.value);
            block.hidden = !visible;
        });
    };
    form.querySelectorAll('[data-toggle]').forEach(select => select.addEventListener('change', update));
    update();
});
