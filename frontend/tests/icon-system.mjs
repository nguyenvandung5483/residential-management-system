// Browser-only checks composed with the existing API fixture and list harness.
export async function runIconChecks(h) {
  const {evaluate,check,until,cmd,modal,go,screenshot}=h
  await cmd('Emulation.setFocusEmulationEnabled',{enabled:true})
  await cmd('Page.bringToFront')
  const press = async key => {
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key,code:key,windowsVirtualKeyCode:key==='Enter'?13:27,...(key==='Enter'?{text:'\r',unmodifiedText:'\r'}:{})})
    await cmd('Input.dispatchKeyEvent',{type:'keyUp',key,code:key,windowsVirtualKeyCode:key==='Enter'?13:27})
  }
  check(await evaluate(`(() => {
    const buttons=[...document.querySelectorAll('.ui-row-actions .ui-icon-button')];
    return buttons.length>0&&buttons.every(n=>{
      const r=n.getBoundingClientRect(),svg=n.querySelector('svg'),s=getComputedStyle(svg);
      return r.width===36&&r.height===36&&svg.getBoundingClientRect().width===18&&s.strokeWidth==='1.8px'&&getComputedStyle(n).borderRadius==='8px'&&!!n.getAttribute('aria-label')&&!!n.title;
    });
  })()`),'account icon buttons share 36px target, 18px icon, 1.8 stroke, radius and accessible names')
  check(await evaluate(`(() => {
    const byLabel=label=>[...document.querySelectorAll('.ui-row-actions button')].find(n=>n.getAttribute('aria-label')===label);
    return !!(byLabel('Sửa thông tin account0').querySelector('.lucide-pencil')&&byLabel('Đổi vai trò account0').querySelector('.lucide-shield-check')&&byLabel('Khóa account0').querySelector('.lucide-lock-keyhole')&&byLabel('Mở khóa account2').querySelector('.lucide-lock-keyhole-open'));
  })()`),'account edit/permissions/lock/unlock use correct Lucide glyphs')
  check(await evaluate(`(() => {
    const byLabel=label=>[...document.querySelectorAll('.ui-row-actions button')].find(n=>n.getAttribute('aria-label')===label);
    const color=label=>getComputedStyle(byLabel(label)).color;
    return color('Sửa thông tin account0')==='rgb(37, 99, 235)'&&color('Đổi vai trò account0')==='rgb(124, 58, 237)'&&color('Khóa account0')==='rgb(185, 28, 28)'&&color('Mở khóa account2')==='rgb(21, 128, 61)';
  })()`),'account action colors distinguish edit/permission/lock/unlock')
  await evaluate('document.querySelector(".ui-row-actions .ui-icon-button").focus()')
  await until('document.querySelector("[role=tooltip]:popover-open")')
  check(await evaluate(`(() => {const t=document.querySelector('[role=tooltip]'),r=t.getBoundingClientRect();return document.activeElement.getAttribute('aria-describedby')===t.id&&t.textContent.includes('account0')&&r.left>=0&&r.top>=0&&r.right<=innerWidth&&r.bottom<=innerHeight})()`),'keyboard tooltip names its account and fits viewport above table clipping')
  await screenshot('icons-account-tooltip-1440')
  await press('Escape');await until('!document.querySelector("[role=tooltip]")')
  check(await evaluate('document.activeElement.matches(".ui-icon-button")'),'Escape dismisses tooltip without moving focus')
  await press('Enter');await until('document.getElementById("managed-username")')
  check(await evaluate('document.getElementById("managed-username").value==="account0"&&!!document.querySelector(".ui-modal-heading .lucide-x")'),'keyboard activates compact edit and modal close uses X')
  await evaluate('document.querySelector(".ui-modal-heading button").focus()');await until('document.querySelector("dialog [role=tooltip]:popover-open")')
  check(await evaluate('document.querySelector("[role=tooltip]").closest("dialog")===document.querySelector("dialog[open]")'),'tooltip belongs to modal top layer')
  await modal('icon system edit modal')
  await press('Escape')
  await evaluate(`(() => {const b=[...document.querySelectorAll('.ui-row-actions button')].find(n=>n.getAttribute('aria-label')==='Khóa account3');b.parentElement.focus();b.click()})()`)
  await until('document.querySelector("[role=tooltip]:popover-open")')
  check(await evaluate('!document.querySelector("dialog[open]")&&document.querySelector("[role=tooltip]").textContent.includes("Chỉ được khóa")'),'disabled lock explains residency rule and cannot activate')
  await evaluate('document.activeElement.blur()')
  const expected=[['/dashboard','layout-dashboard'],['/apartments','building-2'],['/households','house'],['/residents','users-round'],['/residence-requests','clipboard-list'],['/users','shield-check'],['/profile','user-round']]
  for(const [path,icon] of expected) {
    check(await evaluate(`(() => {const svg=document.querySelector('nav a[href="${path}"] svg');return svg?.classList.contains('lucide-${icon}')&&svg.getBoundingClientRect().width===20})()`),'sidebar uses '+icon+' at 20px')
  }
  check(await evaluate('!!document.querySelector(".sidebar-brand svg:not(.lucide)")'),'BlueMoon brand SVG is preserved')
  await go('/households');await until('document.querySelectorAll(".ui-stat-card svg").length===3')
  check(await evaluate('[...document.querySelectorAll(".ui-stat-card svg")].every(n=>n.getBoundingClientRect().width===24&&n.getBoundingClientRect().height===24)'),'StatCard glyphs use 24px token')
  await go('/users')
}
