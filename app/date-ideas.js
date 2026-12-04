const outingCategories = new Set(['Food', 'Arts', 'Film', 'Comedy', 'Music']);
const youthProgram = /\b(kids?|children|toddlers?|preschool|teens?|story[ -]?time)\b/i;
const explicitDateIdea = /\b(date[ -]night|couples['’]?(?: night| class| workshop))\b/i;

function isDateIdea(event) {
  return !youthProgram.test(event.title) &&
    (outingCategories.has(event.category) || explicitDateIdea.test(event.title));
}
